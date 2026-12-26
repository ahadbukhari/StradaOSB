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
        java.util.ArrayDeque<String> folders = new java.util.ArrayDeque<>();
        java.util.HashSet<String> visited = new java.util.HashSet<>();
        folders.add(DocumentsContract.getTreeDocumentId(tree));
        while (!folders.isEmpty() && visited.size() < 512 && songs.size() < 10000) {
            if (Thread.currentThread().isInterrupted()) break;
            String folder = folders.removeFirst();
            if (!visited.add(folder)) continue;
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder);
            try (Cursor cursor = context.getContentResolver().query(children,
                    new String[]{"document_id", "_display_name", "mime_type"}, null, null, null)) {
                while (cursor != null && cursor.moveToNext() && songs.size() < 10000) {
                    String id = cursor.getString(0), name = cursor.getString(1), type = cursor.getString(2);
                    if (id == null) continue;
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(type)) folders.addLast(id);
                    else if (name != null && isAudio(name, type)) {
                        songs.add(new Song(DocumentsContract.buildDocumentUriUsingTree(tree, id), name));
                    }
                }
            } catch (RuntimeException e) {
                if (visited.size() == 1) throw e;
            }
        }
        Collections.sort(songs, new Comparator<Song>() {
            @Override public int compare(Song first, Song second) {
                return first.name.compareToIgnoreCase(second.name);
            }
        });
        return songs;
    }

    private static boolean isAudio(String name, String type) {
        if (type != null && type.startsWith("audio/")) return true;
        int dot = name.lastIndexOf('.');
        if (dot < 0) return false;
        String extension = name.substring(dot + 1).toLowerCase(java.util.Locale.US);
        return java.util.Arrays.asList("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr")
            .contains(extension);
    }

    private final Context context;
    private final AudioManager audio;
    private final Runnable changed;
    private List<Song> songs = Collections.emptyList();
    private final List<Integer> playOrder = new ArrayList<>();
    private boolean shuffle;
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
    void setSongs(List<Song> songs, boolean shuffle) {
        stop();
        this.songs = songs;
        this.shuffle = shuffle;
        rebuildOrder();
        index = playOrder.isEmpty() ? 0 : playOrder.get(0);
    }

    void setShuffle(boolean enabled) {
        if (shuffle == enabled) return;
        shuffle = enabled;
        rebuildOrder();
        if (enabled && !playOrder.isEmpty()) Collections.swap(playOrder, 0, playOrder.indexOf(index));
    }

    private void rebuildOrder() {
        playOrder.clear();
        for (int i = 0; i < songs.size(); i++) playOrder.add(i);
        if (shuffle) Collections.shuffle(playOrder);
    }

    String[] songNames() {
        String[] names = new String[songs.size()];
        for (int i = 0; i < names.length; i++) names[i] = songs.get(i).name;
        return names;
    }

    int currentSong() { return songs.isEmpty() ? -1 : index; }

    void playSong(int song) {
        if (song < 0 || song >= songs.size()) return;
        index = song;
        play();
    }
    String title() { return songs.isEmpty() ? "" : songs.get(index).name; }
    String state() { return ready ? (player.isPlaying() ? "Playing" : "Paused") : state; }
    boolean playing() { return ready && player.isPlaying(); }
    /** Milliseconds, or -1 while nothing is loaded. */
    int position() { return ready ? player.getCurrentPosition() : -1; }
    int duration() { return ready ? player.getDuration() : -1; }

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
        int position = playOrder.indexOf(index);
        index = playOrder.get((position + delta + playOrder.size()) % playOrder.size());
        play();
    }

    private boolean requestFocus() {
        return audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    void play() {
        stop();
        if (songs.isEmpty()) return;
        if (!requestFocus()) {
            state = "Audio unavailable";
            changed();
            return;
        }
        MediaPlayer next = new MediaPlayer();
        player = next;
        state = "Loading";
        try {
            next.setAudioStreamType(AudioManager.STREAM_MUSIC);
            next.setDataSource(context, songs.get(index).uri);
            next.setOnPreparedListener(mp -> {
                if (player != mp) return;
                try {
                    mp.start();
                    ready = true;
                    changed();
                } catch (IllegalStateException e) { failed(); }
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
