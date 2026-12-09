package com.stradaos.launcher;

import android.content.Context;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class FolderMusic {
    static final class Song {
        final Uri uri;
        final String name;
        Song(Uri uri, String name) { this.uri = uri; this.name = name; }
    }

    static List<Song> scan(Context context, Uri tree) {
        List<Song> songs = new ArrayList<>();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        try (Cursor cursor = context.getContentResolver().query(children,
                new String[]{"document_id", "_display_name", "mime_type"}, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String type = cursor.getString(2);
                String name = cursor.getString(1);
                if (name != null && type != null && type.startsWith("audio/")) {
                    songs.add(new Song(DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)), name));
                }
            }
        }
        Collections.sort(songs, new Comparator<Song>() {
            @Override public int compare(Song first, Song second) {
                return first.name.compareToIgnoreCase(second.name);
            }
        });
        return songs;
    }

    private final Context context;
    private final AudioManager audio;
    private final Runnable changed;
    private List<Song> songs = Collections.emptyList();
    private MediaPlayer player;
    private int index;
    private boolean ready;
    private String state = "Stopped";

    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        if (change < 0 && ready && player != null && player.isPlaying()) {
            player.pause();
            changed();
        } else if (change < 0 && !ready) stop();
    };

    FolderMusic(Context context, Runnable changed) {
        this.context = context;
        this.changed = changed;
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
    }

    private void changed() { changed.run(); }
    void setSongs(List<Song> songs) { stop(); this.songs = songs; index = 0; }
    String title() { return songs.isEmpty() ? "" : songs.get(index).name; }
    String state() { return ready ? (player.isPlaying() ? "Playing" : "Paused") : state; }
    boolean playing() { return ready && player.isPlaying(); }

    void resume() {
        if (player == null) play();
        else if (ready && !player.isPlaying() && requestFocus()) {
            player.start();
            changed();
        }
    }

    void toggle() {
        if (player == null) play();
        else if (ready && player.isPlaying()) {
            player.pause();
            audio.abandonAudioFocus(focus);
            changed();
        } else if (ready && requestFocus()) {
            player.start();
            changed();
        }
    }

    void skip(int delta) {
        if (songs.isEmpty()) return;
        index = (index + delta + songs.size()) % songs.size();
        play();
    }

    private boolean requestFocus() {
        return audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    void play() {
        stop();
        if (songs.isEmpty() || !requestFocus()) return;
        MediaPlayer next = new MediaPlayer();
        player = next;
        state = "Loading";
        try {
            next.setAudioStreamType(AudioManager.STREAM_MUSIC);
            next.setDataSource(context, songs.get(index).uri);
            next.setOnPreparedListener(mp -> {
                if (player != mp) return;
                ready = true;
                mp.start();
                changed();
            });
            next.setOnCompletionListener(mp -> { if (player == mp) skip(1); });
            next.setOnErrorListener((mp, what, extra) -> { if (player == mp) failed(); return true; });
            next.prepareAsync();
        } catch (Exception e) {
            failed();
        }
        changed();
    }

    private void failed() { stop(); state = "Cannot play file"; changed(); }

    void stop() {
        if (player != null) {
            player.release();
            player = null;
            audio.abandonAudioFocus(focus);
        }
        ready = false;
        state = "Stopped";
        changed();
    }
}
