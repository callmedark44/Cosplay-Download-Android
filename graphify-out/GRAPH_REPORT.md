# Graph Report - /home/hanekawa/RemGodCatcher/android  (2026-07-14)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 425 nodes · 777 edges · 19 communities
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 14 edges (avg confidence: 0.74)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ba29b14b`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- script.js
- ZoomableImageView
- SearchFragment
- DownloadManager
- app.js
- app_android.js
- DownloadStatus
- CosplayScraper
- DownloadAdapter
- AppDatabase.kt
- .onCreateView
- BrowseViewModel
- GalleryAdapter
- TagSuggestionAdapter
- TagRepository
- MainActivity

## God Nodes (most connected - your core abstractions)
1. `DownloadManager` - 31 edges
2. `BrowseViewModel` - 19 edges
3. `GalleryAdapter` - 17 edges
4. `ZoomableImageView` - 17 edges
5. `CosplayScraper` - 16 edges
6. `SearchFragment` - 15 edges
7. `Gallery` - 13 edges
8. `DownloadProgress` - 13 edges
9. `BrowseFragment` - 12 edges
10. `TagRepository` - 11 edges

## Surprising Connections (you probably didn't know these)
- `DownloadManager` --references--> `AppDatabase`  [EXTRACTED]
  app/src/main/java/org/remgodcatcher/cosplaydownloader/data/download/DownloadManager.kt → app/src/main/java/org/remgodcatcher/cosplaydownloader/data/db/AppDatabase.kt
- `GalleryAdapter` --references--> `GalleryListItem`  [EXTRACTED]
  app/src/main/java/org/remgodcatcher/cosplaydownloader/ui/browse/GalleryAdapter.kt → app/src/main/java/org/remgodcatcher/cosplaydownloader/data/model/Gallery.kt
- `BrowseViewModel` --references--> `GalleryListItem`  [EXTRACTED]
  app/src/main/java/org/remgodcatcher/cosplaydownloader/viewmodel/BrowseViewModel.kt → app/src/main/java/org/remgodcatcher/cosplaydownloader/data/model/Gallery.kt
- `BrowseViewModel` --references--> `Pagination`  [EXTRACTED]
  app/src/main/java/org/remgodcatcher/cosplaydownloader/viewmodel/BrowseViewModel.kt → app/src/main/java/org/remgodcatcher/cosplaydownloader/data/model/Gallery.kt
- `DownloadAdapter` --references--> `DownloadProgress`  [EXTRACTED]
  app/src/main/java/org/remgodcatcher/cosplaydownloader/ui/downloads/DownloadAdapter.kt → app/src/main/java/org/remgodcatcher/cosplaydownloader/data/model/Gallery.kt

## Import Cycles
- None detected.

## Communities (19 total, 0 thin omitted)

### Community 0 - "script.js"
Cohesion: 0.06
Nodes (37): addFavoriteFromImage(), applyRenderTheme(), browseFolder(), changeThemeMode(), clearHistory(), clearImageHistory(), favoriteTags, globalNetConfig (+29 more)

### Community 1 - "ZoomableImageView"
Cohesion: 0.11
Nodes (19): android, ImageHasher, Context, String, Uri, GestureListener, Boolean, Int (+11 more)

### Community 2 - "SearchFragment"
Cohesion: 0.07
Nodes (19): CosplayApp, BrowseFragment, Bundle, Fragment, LayoutInflater, View, ViewGroup, Bundle (+11 more)

### Community 3 - "DownloadManager"
Cohesion: 0.14
Nodes (14): DownloadManager, Boolean, Context, Int, List, Map, Pair, String (+6 more)

### Community 4 - "app.js"
Cohesion: 0.13
Nodes (28): api, cancelDl(), currentGalleries, deselectAll(), displayGalleries(), displayPagination(), dlItem(), downloadedUrls (+20 more)

### Community 5 - "app_android.js"
Cohesion: 0.14
Nodes (28): api, cancelDl(), currentGalleries, deselectAll(), displayGalleries(), displayPagination(), dlItem(), downloadedUrls (+20 more)

### Community 6 - "DownloadStatus"
Cohesion: 0.09
Nodes (21): DownloadStatus, CANCELLED, COMPLETED, DOWNLOADING, EMPTY, ERROR, NOT_FOUND, QUEUED (+13 more)

### Community 7 - "CosplayScraper"
Cohesion: 0.21
Nodes (10): Gallery, Pagination, CosplayScraper, Boolean, Int, List, Pair, String (+2 more)

### Community 8 - "DownloadAdapter"
Cohesion: 0.12
Nodes (15): DownloadAdapter, Int, ListAdapter, RecyclerView, ViewGroup, ViewHolder, ViewHolder, DownloadsFragment (+7 more)

### Community 9 - "AppDatabase.kt"
Cohesion: 0.14
Nodes (11): AppDatabase, DownloadedUrl, DownloadedUrlDao, getInstance(), ImageHash, ImageHashDao, Boolean, Context (+3 more)

### Community 10 - ".onCreateView"
Cohesion: 0.14
Nodes (14): ActivityGalleryDetailBinding, GalleryDetailActivity, ImageFragment, ImagePagerAdapter, AppCompatActivity, Bundle, Fragment, Int (+6 more)

### Community 11 - "BrowseViewModel"
Cohesion: 0.15
Nodes (8): androidx, BrowseViewModel, Boolean, Int, List, LiveData, String, ViewModel

### Community 12 - "GalleryAdapter"
Cohesion: 0.24
Nodes (9): GalleryAdapter, HeaderViewHolder, ItemViewHolder, Int, ListAdapter, Map, RecyclerView, String (+1 more)

### Community 13 - "TagSuggestionAdapter"
Cohesion: 0.22
Nodes (8): Int, List, RecyclerView, String, ViewGroup, ViewHolder, TagSuggestionAdapter, ViewHolder

### Community 14 - "TagRepository"
Cohesion: 0.31
Nodes (6): Boolean, Context, Int, List, String, TagRepository

### Community 15 - "MainActivity"
Cohesion: 0.33
Nodes (4): ActivityMainBinding, AppCompatActivity, Bundle, MainActivity

## Knowledge Gaps
- **29 isolated node(s):** `currentGalleries`, `selectedUrls`, `selectedGalleryData`, `trackedDownloads`, `downloadedUrls` (+24 more)
  These have ≤1 connection - possible missing edges or undocumented components.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `DownloadProgress` connect `DownloadManager` to `DownloadAdapter`, `DownloadStatus`?**
  _High betweenness centrality (0.210) - this node is a cross-community bridge._
- **Why does `DownloadViewModel` connect `DownloadStatus` to `.onCreateView`?**
  _High betweenness centrality (0.201) - this node is a cross-community bridge._
- **What connects `currentGalleries`, `selectedUrls`, `selectedGalleryData` to the rest of the system?**
  _29 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `script.js` be split into smaller, more focused modules?**
  _Cohesion score 0.05584415584415584 - nodes in this community are weakly interconnected._
- **Should `ZoomableImageView` be split into smaller, more focused modules?**
  _Cohesion score 0.10569105691056911 - nodes in this community are weakly interconnected._
- **Should `SearchFragment` be split into smaller, more focused modules?**
  _Cohesion score 0.07112375533428165 - nodes in this community are weakly interconnected._
- **Should `DownloadManager` be split into smaller, more focused modules?**
  _Cohesion score 0.13940256045519203 - nodes in this community are weakly interconnected._