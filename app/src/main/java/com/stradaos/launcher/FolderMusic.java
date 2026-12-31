package com.stradaos.launcher;

import android.content.Context;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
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
                    // hidden files and folders, such as the "._song.mp3" copies macOS leaves on USB drives
                    if (name != null && name.startsWith(".")) continue;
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
    private Keys keys;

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

    private void changed() {
        if (keys != null) keys.update();
        changed.run();
    }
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
        releasePlayer();
        if (songs.isEmpty()) {
            stop();
            return;
        }
        if (!requestFocus()) {
            state = "Audio unavailable";
            changed();
            return;
        }
        MediaPlayer next = new MediaPlayer();
        player = next;
        state = "Loading";
        if (keys == null && Build.VERSION.SDK_INT >= 21) keys = new Keys();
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
        releasePlayer();
        state = "Stopped";
        changed();
    }

    /** Stops for good and gives the media session back to the system. */
    void release() {
        stop();
        if (keys != null) keys.session.release();
        keys = null;
    }

    /** True while a song is loaded or loading, playing or paused. */
    boolean active() { return player != null; }

    private void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
            audio.abandonAudioFocus(focus);
        }
        ready = false;
    }

    /**
     * Steering wheel and headset buttons. Android sends media keys to the media session of whoever is playing, so
     * folder music needs its own. Android 5+ (folder selection needs it too).
     */
    @android.annotation.TargetApi(21)
    private final class Keys extends MediaSession.Callback {
        final MediaSession session = new MediaSession(context, "Folder music");

        Keys() {
            session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            session.setCallback(this, new Handler(Looper.getMainLooper()));
        }

        void update() {
            int now = player == null ? PlaybackState.STATE_STOPPED : !ready ? PlaybackState.STATE_BUFFERING
                : player.isPlaying() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP)
                .setState(now, ready && player != null ? player.getCurrentPosition() : 0, 1f)
                .build());
            if (player != null) session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title())
                .build());
            session.setActive(player != null);
        }

        @Override public void onPlay() { resume(); }
        @Override public void onPause() { if (ready && player.isPlaying()) toggle(); }
        @Override public void onSkipToNext() { skip(1); }
        @Override public void onSkipToPrevious() { skip(-1); }
        @Override public void onStop() { FolderMusic.this.stop(); }
    }
}
