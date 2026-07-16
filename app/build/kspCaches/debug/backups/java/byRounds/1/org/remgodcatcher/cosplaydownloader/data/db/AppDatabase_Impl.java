package org.remgodcatcher.cosplaydownloader.data.db;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AppDatabase_Impl extends AppDatabase {
  private volatile DownloadedUrlDao _downloadedUrlDao;

  private volatile ImageHashDao _imageHashDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `downloaded_urls` (`url` TEXT NOT NULL, PRIMARY KEY(`url`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `image_hashes` (`hash` TEXT NOT NULL, `path` TEXT NOT NULL, `size` INTEGER NOT NULL, PRIMARY KEY(`hash`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '6f3301245a96f3db36e321a125546210')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `downloaded_urls`");
        db.execSQL("DROP TABLE IF EXISTS `image_hashes`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsDownloadedUrls = new HashMap<String, TableInfo.Column>(1);
        _columnsDownloadedUrls.put("url", new TableInfo.Column("url", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysDownloadedUrls = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesDownloadedUrls = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoDownloadedUrls = new TableInfo("downloaded_urls", _columnsDownloadedUrls, _foreignKeysDownloadedUrls, _indicesDownloadedUrls);
        final TableInfo _existingDownloadedUrls = TableInfo.read(db, "downloaded_urls");
        if (!_infoDownloadedUrls.equals(_existingDownloadedUrls)) {
          return new RoomOpenHelper.ValidationResult(false, "downloaded_urls(org.remgodcatcher.cosplaydownloader.data.db.DownloadedUrl).\n"
                  + " Expected:\n" + _infoDownloadedUrls + "\n"
                  + " Found:\n" + _existingDownloadedUrls);
        }
        final HashMap<String, TableInfo.Column> _columnsImageHashes = new HashMap<String, TableInfo.Column>(3);
        _columnsImageHashes.put("hash", new TableInfo.Column("hash", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsImageHashes.put("path", new TableInfo.Column("path", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsImageHashes.put("size", new TableInfo.Column("size", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysImageHashes = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesImageHashes = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoImageHashes = new TableInfo("image_hashes", _columnsImageHashes, _foreignKeysImageHashes, _indicesImageHashes);
        final TableInfo _existingImageHashes = TableInfo.read(db, "image_hashes");
        if (!_infoImageHashes.equals(_existingImageHashes)) {
          return new RoomOpenHelper.ValidationResult(false, "image_hashes(org.remgodcatcher.cosplaydownloader.data.db.ImageHash).\n"
                  + " Expected:\n" + _infoImageHashes + "\n"
                  + " Found:\n" + _existingImageHashes);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "6f3301245a96f3db36e321a125546210", "cf6eca2641b531aa475d85007332a4c9");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "downloaded_urls","image_hashes");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `downloaded_urls`");
      _db.execSQL("DELETE FROM `image_hashes`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(DownloadedUrlDao.class, DownloadedUrlDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(ImageHashDao.class, ImageHashDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public DownloadedUrlDao downloadedUrlDao() {
    if (_downloadedUrlDao != null) {
      return _downloadedUrlDao;
    } else {
      synchronized(this) {
        if(_downloadedUrlDao == null) {
          _downloadedUrlDao = new DownloadedUrlDao_Impl(this);
        }
        return _downloadedUrlDao;
      }
    }
  }

  @Override
  public ImageHashDao imageHashDao() {
    if (_imageHashDao != null) {
      return _imageHashDao;
    } else {
      synchronized(this) {
        if(_imageHashDao == null) {
          _imageHashDao = new ImageHashDao_Impl(this);
        }
        return _imageHashDao;
      }
    }
  }
}
