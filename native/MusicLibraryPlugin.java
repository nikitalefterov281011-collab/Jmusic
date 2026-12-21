package com.myplayer.app;

import android.Manifest;
import android.content.ContentUris;
import android.database.Cursor;
import android.os.Build;
import android.provider.MediaStore;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
    name = "MusicLibrary",
    permissions = {
        @Permission(alias = "audio13", strings = { Manifest.permission.READ_MEDIA_AUDIO }),
        @Permission(alias = "legacy", strings = { Manifest.permission.READ_EXTERNAL_STORAGE })
    }
)
public class MusicLibraryPlugin extends Plugin {

    private String alias() {
        return Build.VERSION.SDK_INT >= 33 ? "audio13" : "legacy";
    }

    @PluginMethod
    public void scan(PluginCall call) {
        if (getPermissionState(alias()) != PermissionState.GRANTED) {
            requestPermissionForAlias(alias(), call, "afterPermission");
            return;
        }
        doScan(call);
    }

    @PermissionCallback
    private void afterPermission(PluginCall call) {
        if (getPermissionState(alias()) == PermissionState.GRANTED) {
            doScan(call);
        } else {
            call.reject("denied");
        }
    }

    private void doScan(final PluginCall call) {
        new Thread(() -> {
            try {
                JSArray list = new JSArray();
                String[] projection = {
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DISPLAY_NAME
                };
                String selection = MediaStore.Audio.Media.MIME_TYPE + " LIKE 'audio/%' AND "
                    + MediaStore.Audio.Media.DURATION + " >= 30000 AND "
                    + MediaStore.Audio.Media.IS_RINGTONE + " = 0 AND "
                    + MediaStore.Audio.Media.IS_NOTIFICATION + " = 0 AND "
                    + MediaStore.Audio.Media.IS_ALARM + " = 0";
                try (Cursor c = getContext().getContentResolver().query(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null,
                        MediaStore.Audio.Media.DATE_ADDED + " DESC")) {
                    if (c != null) {
                        while (c.moveToNext()) {
                            long id = c.getLong(0);
                            JSObject o = new JSObject();
                            o.put("id", id);
                            o.put("title", c.getString(1));
                            o.put("artist", c.getString(2));
                            o.put("album", c.getString(3));
                            o.put("duration", c.getLong(4) / 1000.0);
                            o.put("name", c.getString(5));
                            o.put("uri", ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString());
                            list.put(o);
                        }
                    }
                }
                JSObject result = new JSObject();
                result.put("tracks", list);
                call.resolve(result);
            } catch (Exception e) {
                call.reject(String.valueOf(e.getMessage()));
            }
        }).start();
    }
}
