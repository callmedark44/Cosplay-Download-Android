package org.remgodcatcher.cosplaydownloader.ui.detail

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import androidx.core.view.WindowCompat
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import coil.load
import org.remgodcatcher.cosplaydownloader.databinding.ActivityGalleryDetailBinding
import org.remgodcatcher.cosplaydownloader.viewmodel.DownloadViewModel

class GalleryDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGalleryDetailBinding
    private lateinit var viewModel: DownloadViewModel
    private var uiVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[DownloadViewModel::class.java]
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val galleryUrl = intent.getStringExtra("gallery_url") ?: return
        val galleryTitle = intent.getStringExtra("gallery_title") ?: "Gallery"

        binding.toolbar.title = galleryTitle
        binding.toolbar.setTitleTextColor(android.graphics.Color.WHITE)
        binding.toolbar.navigationIcon?.setTint(android.graphics.Color.WHITE)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.root.setOnClickListener { toggleUI() }

        viewModel.galleryDetail.observe(this) { detail ->
            if (detail != null) {
                if (detail.imageUrls.isEmpty()) {
                    binding.viewPager.visibility = View.GONE
                    binding.notFoundText.visibility = View.VISIBLE
                    binding.downloadButton.isEnabled = false
                } else {
                    binding.viewPager.visibility = View.VISIBLE
                    binding.notFoundText.visibility = View.GONE
                    val total = detail.imageUrls.size
                    val adapter = ImagePagerAdapter(this, detail.imageUrls)
                    binding.viewPager.adapter = adapter
                    binding.viewPager.offscreenPageLimit = 3
                    binding.currentPageEditText.setText("1")
                    binding.totalPageText.text = total.toString()
                    binding.currentPageEditText.setOnEditorActionListener { _, actionId, _ ->
                        if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                            val text = binding.currentPageEditText.text?.toString()?.trim() ?: ""
                            val page = text.toIntOrNull()
                            if (page != null && page in 1..total) {
                                binding.viewPager.currentItem = page - 1
                            } else {
                                binding.currentPageEditText.setText((binding.viewPager.currentItem + 1).toString())
                                binding.currentPageEditText.error = "1-$total"
                            }
                            binding.currentPageEditText.clearFocus()
                            true
                        } else false
                    }
                    binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                        override fun onPageSelected(position: Int) {
                            binding.currentPageEditText.setText("${position + 1}")
                        }
                    })
                    binding.downloadButton.isEnabled = true
                    binding.downloadButton.setOnClickListener {
                        viewModel.downloadGallery(detail.url, detail.title, detail.imageUrls)
                        Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        viewModel.downloading.observe(this) { downloading ->
            binding.downloadButton.isEnabled = !downloading
            binding.downloadButton.text = if (downloading) "Downloading..." else "Download All"
        }

        viewModel.loadGalleryDetail(galleryUrl)

        binding.root.post {
            if (Build.VERSION.SDK_INT >= 30) {
                window.insetsController?.hide(WindowInsets.Type.statusBars())
                window.insetsController?.hide(WindowInsets.Type.navigationBars())
            }
            binding.toolbar.translationY = -binding.toolbar.height.toFloat()
            binding.bottomBar.translationY = binding.bottomBar.height.toFloat()
            binding.toolbar.visibility = View.INVISIBLE
            binding.toolbar.isClickable = false
            binding.bottomBar.visibility = View.INVISIBLE
            binding.bottomBar.isClickable = false
            uiVisible = false
        }
    }

    fun toggleUI() {
        uiVisible = !uiVisible
        val toolbar = binding.toolbar
        val bottomBar = binding.bottomBar

        if (uiVisible) {
            if (Build.VERSION.SDK_INT >= 30) {
                window.insetsController?.show(WindowInsets.Type.statusBars())
                window.insetsController?.show(WindowInsets.Type.navigationBars())
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            }
            toolbar.visibility = View.VISIBLE
            toolbar.isClickable = true
            bottomBar.visibility = View.VISIBLE
            bottomBar.isClickable = true
            toolbar.animate()
                .translationY(0f)
                .setDuration(300)
                .start()
            bottomBar.animate()
                .translationY(0f)
                .setDuration(300)
                .start()
        } else {
            if (Build.VERSION.SDK_INT >= 30) {
                window.insetsController?.hide(WindowInsets.Type.statusBars())
                window.insetsController?.hide(WindowInsets.Type.navigationBars())
            }
            toolbar.animate()
                .translationY(-toolbar.height.toFloat())
                .setDuration(300)
                .withEndAction {
                    toolbar.visibility = View.INVISIBLE
                    toolbar.isClickable = false
                }
                .start()
            bottomBar.animate()
                .translationY(bottomBar.height.toFloat())
                .setDuration(300)
                .withEndAction {
                    bottomBar.visibility = View.INVISIBLE
                    bottomBar.isClickable = false
                }
                .start()
        }
    }
}

class ImagePagerAdapter(
    activity: AppCompatActivity,
    private val imageUrls: List<String>
) : FragmentStateAdapter(activity) {

    override fun getItemCount() = imageUrls.size

    override fun createFragment(position: Int): Fragment {
        return ImageFragment.newInstance(imageUrls[position])
    }
}

class ImageFragment : Fragment() {

    companion object {
        fun newInstance(imageUrl: String): ImageFragment {
            return ImageFragment().apply {
                arguments = Bundle().apply { putString("image_url", imageUrl) }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        return ZoomableImageView(requireContext()).apply {
            setOnClickListener {
                (requireActivity() as? GalleryDetailActivity)?.toggleUI()
            }
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            val url = arguments?.getString("image_url") ?: ""
            load(url) { crossfade(true) }
        }
    }
}
