package com.stradaos.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class PriusFilesActivity extends Activity {
    private static final int REQ_PERMISSION = 10, REQ_TREE = 11;
    private static final String PREF = "prius_files", PREF_TREE = "usb_tree";
    private static final int BG = Color.rgb(13, 18, 25),
            PANEL = 0xE9343539,
            PANEL2 = 0xEA414247,
            MUTED = Color.rgb(151, 163, 177),
            WHITE = Color.rgb(239, 243, 247),
            AMBER = CarTheme.MERIDIAN_ACCENT,
            LINE = Color.rgb(47, 58, 71);
    private int backgroundColor;
    private boolean studio;
    private LinearLayout root, storageRow, listBox, crumbs;
    private TextView status, title;
    private EditText search;
    private File currentDir;
    private Uri treeUri;
    private String treeDocId;
    private final ArrayList<String> docStack = new ArrayList<>();
    private final Handler handler = new Handler();
    static final String EXTRA_DOWNLOADS = "downloads";
    private boolean transferring;
    private boolean usbMode = false;
    private TransferItem pendingTransfer;
    private boolean pendingMove;

    private static final class TransferItem {
        File file;
        String docId, name, mime;
        boolean directory, usb;
    }

    private static final class Destination {
        File file;
        String docId;
        boolean usb;
    }

    private final SharedPreferences prefs() {
        return getSharedPreferences(PREF, MODE_PRIVATE);
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        studio = CarStudioTabs.requested(getIntent()) == CarStudioTabs.Tab.FILES;
        backgroundColor = studio ? 0xFF141C24 : CarTheme.background(this, false);
        getWindow().setStatusBarColor(backgroundColor);
        getWindow().setNavigationBarColor(backgroundColor);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setImmersive();
        buildShell();
        loadTree();
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED)
            requestPermissions(
                    new String[] {
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    },
                    REQ_PERMISSION);
        else showInitialFolder();
    }

    private void showInitialFolder() {
        showInternal();
        if (getIntent().getBooleanExtra(EXTRA_DOWNLOADS, false)) {
            File downloads =
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (downloads.isDirectory()) {
                currentDir = downloads;
                renderList();
            }
        }
    }

    private void setImmersive() {
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) setImmersive();
    }

    private ImageView iconView(int resource, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(resource);
        v.setColorFilter(studio && color == AMBER ? 0xFFA3D4E9 : color);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        return v;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + .5f);
    }

    private android.graphics.drawable.Drawable shape(int color, int radius, int stroke) {
        if (studio) {
            int fill = color == BG ? backgroundColor : color == AMBER ? 0xFFA3D4E9
                : color == PANEL2 ? 0xFF283744 : color == PANEL ? 0xFF1E2934 : color;
            int outline = stroke == AMBER ? 0xFF709BB6 : stroke == LINE ? 0xFF3A4D5E : 0;
            return CarStudioTabs.utilitySurface(this, fill, radius == 0 ? 0 : Math.max(radius, 14), outline);
        }
        GradientDrawable surface = new GradientDrawable();
        int tinted = color == BG ? backgroundColor : CarTheme.mix(backgroundColor, color, 0.32f);
        surface.setColor(color == AMBER ? color : (color & 0xFF000000) | (tinted & 0xFFFFFF));
        surface.setCornerRadius(dp(radius));
        if (stroke == AMBER) surface.setStroke(dp(1), stroke);
        return CarTheme.withGrain(surface, dp(radius));
    }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(studio && color == AMBER ? 0xFFA3D4E9 : color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private LinearLayout row() {
        LinearLayout x = new LinearLayout(this);
        x.setOrientation(LinearLayout.HORIZONTAL);
        x.setGravity(Gravity.CENTER_VERTICAL);
        return x;
    }

    private LinearLayout col() {
        LinearLayout x = new LinearLayout(this);
        x.setOrientation(LinearLayout.VERTICAL);
        return x;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private void buildShell() {
        root = col();
        boolean wide = getResources().getConfiguration().screenWidthDp >= 720;
        root.setPadding(dp(8), dp(6), dp(8), dp(6));
        root.setBackground(shape(BG, 0, 0));
        CarStudioTabs.setUtilityContent(this, root, CarStudioTabs.Tab.FILES);
        LinearLayout top = row();
        root.addView(top, lp(-1, 50));
        ImageView launcherHome = iconView(R.drawable.prius_ic_home, AMBER);
        launcherHome.setPadding(dp(7), dp(7), dp(7), dp(7));
        launcherHome.setBackground(shape(PANEL2, 10, LINE));
        if (CarStudioTabs.requested(getIntent()) != CarStudioTabs.Tab.FILES)
            top.addView(launcherHome, lp(48, 48));
        launcherHome.setContentDescription("Launcher home");
        launcherHome.setOnClickListener(v -> goLauncherHome());
        ImageView up = iconView(R.drawable.prius_ic_back, WHITE);
        up.setPadding(dp(8), dp(8), dp(8), dp(8));
        up.setBackground(shape(PANEL2, studio ? 24 : 10, LINE));
        LinearLayout.LayoutParams upP = lp(48, 48);
        upP.leftMargin = dp(8);
        top.addView(up, upP);
        up.setContentDescription("Parent folder");
        up.setOnClickListener(v -> goUp());
        TextView toolbarTitle = label("Files", 17, WHITE, true);
        toolbarTitle.setPadding(dp(9), 0, 0, 0);
        top.addView(toolbarTitle, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout usb = row();
        usb.setGravity(Gravity.CENTER);
        usb.setPadding(dp(12), 0, dp(12), 0);
        usb.setBackground(shape(AMBER, studio ? 24 : 10, 0));
        ImageView usbPlus = iconView(R.drawable.prius_ic_add, BG);
        usb.addView(usbPlus, lp(20, 20));
        TextView usbText = label("ADD USB", 12, BG, true);
        LinearLayout.LayoutParams ubp = lp(-2, -1);
        ubp.leftMargin = dp(5);
        usb.addView(usbText, ubp);
        usb.setOnClickListener(v -> pickUsb());
        top.addView(usb, lp(94, 48));
        ImageView refresh = iconView(R.drawable.prius_ic_refresh, WHITE);
        refresh.setPadding(dp(8), dp(8), dp(8), dp(8));
        refresh.setBackground(shape(PANEL2, studio ? 24 : 10, LINE));
        LinearLayout.LayoutParams rp = lp(48, 48);
        rp.leftMargin = dp(8);
        top.addView(refresh, rp);
        refresh.setContentDescription("Refresh files");
        refresh.setOnClickListener(v -> refreshStorage());
        storageRow = row();
        LinearLayout.LayoutParams sr = lp(-1, 54);
        sr.topMargin = dp(5);
        sr.bottomMargin = dp(5);
        root.addView(storageRow, sr);
        LinearLayout content = row();
        content.setGravity(Gravity.TOP);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        if (wide) {
            LinearLayout side = col();
            side.setPadding(dp(8), dp(9), dp(8), dp(8));
            side.setBackground(shape(PANEL, 18, LINE));
            LinearLayout.LayoutParams sl = lp(194, -1);
            sl.rightMargin = dp(14);
            content.addView(side, sl);
            TextView nav = label("LOCATIONS", 10, MUTED, true);
            nav.setLetterSpacing(.12f);
            side.addView(nav, lp(-1, 26));
            addNav(side, "⌂", "Internal storage", false, () -> showInternal());
            addNav(
                    side,
                    "▣",
                    "USB drive",
                    true,
                    () -> {
                        if (treeUri != null) showUsbRoot();
                        else pickUsb();
                    });
        }
        LinearLayout main = col();
        content.addView(main, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout heading = row();
        main.addView(heading, lp(-1, 30));
        title = label("Internal storage", 17, WHITE, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        status = label("", 11, MUTED, false);
        heading.addView(status, lp(-2, -1));
        LinearLayout tools = row();
        LinearLayout.LayoutParams tl = lp(-1, 48);
        tl.topMargin = dp(6);
        tl.bottomMargin = dp(8);
        main.addView(tools, tl);
        TextView path = label("/", 13, MUTED, false);
        path.setPadding(dp(12), 0, dp(12), 0);
        path.setBackground(shape(PANEL, 10, LINE));
        tools.addView(path, lp(48, -1));
        path.setContentDescription("Storage root");
        path.setOnClickListener(
                v -> {
                    if (usbMode) showUsbRoot();
                    else showInternal();
                });
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        search.setHint("Search this folder");
        search.setPadding(dp(13), 0, dp(12), 0);
        search.setBackground(shape(PANEL, 10, LINE));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, dp(48), 1);
        ep.leftMargin = dp(8);
        tools.addView(search, ep);
        search.addTextChangedListener(
                new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

                    public void onTextChanged(CharSequence s, int st, int before, int count) {
                        renderList();
                    }

                    public void afterTextChanged(android.text.Editable e) {}
                });
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(shape(PANEL, 16, LINE));
        main.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        listBox = col();
        listBox.setPadding(dp(8), dp(7), dp(8), dp(7));
        scroll.addView(listBox);

    }

    private void goLauncherHome() {
        finish();
    }

    private void addNav(LinearLayout host, String icon, String text, boolean usb, Runnable run) {
        LinearLayout item = row();
        item.setPadding(dp(9), 0, dp(8), 0);
        item.setBackground(shape(PANEL2, 11, 0));
        LinearLayout.LayoutParams ip = lp(-1, 48);
        ip.topMargin = dp(6);
        host.addView(item, ip);
        ImageView ic = iconView(usb ? R.drawable.prius_ic_usb : R.drawable.prius_ic_home, AMBER);
        item.addView(ic, lp(27, 27));
        item.addView(label(text, 12, WHITE, true), new LinearLayout.LayoutParams(0, -1, 1));
        item.setOnClickListener(v -> run.run());
    }

    private void loadTree() {
        try {
            String s = prefs().getString(PREF_TREE, null);
            if (s != null) {
                treeUri = Uri.parse(s);
                treeDocId = DocumentsContract.getTreeDocumentId(treeUri);
            }
        } catch (Exception e) {
            treeUri = null;
        }
    }

    private void showInternal() {
        populateStorageCards();
        usbMode = false;
        currentDir = Environment.getExternalStorageDirectory();
        title.setText("Internal storage");
        status.setText("DEVICE STORAGE");
        renderList();
    }

    private void showUsbRoot() {
        populateStorageCards();
        if (treeUri == null) {
            pickUsb();
            return;
        }
        usbMode = true;
        docStack.clear();
        treeDocId = DocumentsContract.getTreeDocumentId(treeUri);
        title.setText("USB drive");
        status.setText("REMOVABLE STORAGE");
        renderList();
    }

    private void pickUsb() {
        if (transferring) return;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_TREE);
        } catch (Exception e) {
            toast("Folder picker unavailable on this device");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQ_TREE && result == RESULT_OK && data != null) {
            Uri u = data.getData();
            try {
                getContentResolver()
                        .takePersistableUriPermission(
                                u,
                                data.getFlags()
                                        & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
                treeUri = u;
                treeDocId = DocumentsContract.getTreeDocumentId(u);
                prefs().edit().putString(PREF_TREE, u.toString()).apply();
                showUsbRoot();
                if (pendingTransfer != null) {
                    TransferItem item = pendingTransfer;
                    boolean move = pendingMove;
                    pendingTransfer = null;
                    showUsbDestination(item, move);
                }
            } catch (Exception e) {
                toast("Could not access that USB folder");
            }
        }
    }

    private void populateStorageCards() {
        if (storageRow == null) return;
        storageRow.removeAllViews();
        long total = Environment.getExternalStorageDirectory().getTotalSpace(),
                free = Environment.getExternalStorageDirectory().getFreeSpace();
        addStorageCard(
                "⌂",
                "INTERNAL",
                human(Math.max(0, total - free)) + " used",
                false,
                () -> showInternal());
        boolean mounted = false;
        try {
            StorageManager sm = (StorageManager) getSystemService(Context.STORAGE_SERVICE);
            for (StorageVolume v : sm.getStorageVolumes())
                if (v.isRemovable() && "mounted".equals(v.getState())) mounted = true;
        } catch (Exception ignored) {
        }
        addStorageCard(
                "▣",
                "USB DRIVE",
                treeUri != null
                        ? "Ready to browse"
                        : (mounted ? "Tap to choose folder" : "Connect a drive"),
                true,
                () -> {
                    if (treeUri != null) showUsbRoot();
                    else pickUsb();
                });
    }

    private void addStorageCard(
            String icon, String name, String info, boolean usb, Runnable click) {
        LinearLayout card = row();
        card.setPadding(dp(12), 0, dp(10), 0);
        card.setBackground(shape(PANEL, 14, LINE));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        if (usb) p.leftMargin = dp(9);
        storageRow.addView(card, p);
        ImageView ic = iconView(usb ? R.drawable.prius_ic_usb : R.drawable.prius_ic_storage, AMBER);
        ic.setPadding(dp(9), dp(9), dp(9), dp(9));
        ic.setBackground(shape(PANEL2, 10, 0));
        card.addView(ic, lp(40, 40));
        LinearLayout text = col();
        text.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -1, 1);
        tp.leftMargin = dp(10);
        card.addView(text, tp);
        text.addView(label(name, 10, MUTED, true), lp(-1, 17));
        text.addView(label(info, 12, WHITE, true), lp(-1, 21));
        card.setOnClickListener(v -> click.run());
    }

    private void refreshStorage() {
        populateStorageCards();
        if (usbMode) renderList();
        else showInternal();
    }

    private void renderList() {
        if (listBox == null) return;
        listBox.removeAllViews();
        if (usbMode) renderUsb();
        else renderFiles();
    }

    private void renderFiles() {
        if (currentDir == null || !currentDir.exists()) {
            empty("Storage is not available");
            return;
        }
        File[] files = currentDir.listFiles();
        if (files == null) {
            empty("Storage permission is needed");
            return;
        }
        List<File> list = new ArrayList<>();
        String q = search.getText().toString().trim().toLowerCase();
        for (File f : files) {
            if (insideSharedStorage(f)
                    && (q.isEmpty()
                            || f.getName().toLowerCase(java.util.Locale.ROOT).contains(q))) {
                list.add(f);
            }
        }
        Collections.sort(
                list,
                new Comparator<File>() {
                    public int compare(File a, File b) {
                        if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
        status.setText(list.size() + " ITEMS");
        if (list.isEmpty()) {
            empty(q.isEmpty() ? "This folder is empty" : "No matching files");
            return;
        }
        for (File f : list) addFileRow(f);
    }

    private void addFileRow(File f) {
        boolean dir = f.isDirectory();
        LinearLayout line = row();
        line.setPadding(dp(9), 0, dp(8), 0);
        LinearLayout.LayoutParams p = lp(-1, 54);
        p.bottomMargin = dp(3);
        listBox.addView(line, p);
        ImageView ico =
                iconView(
                        dir ? R.drawable.prius_ic_folder : fileIcon(f.getName()),
                        dir ? AMBER : Color.rgb(133, 166, 195));
        ico.setPadding(dp(8), dp(8), dp(8), dp(8));
        ico.setBackground(shape(PANEL2, 10, 0));
        line.addView(ico, lp(36, 36));
        LinearLayout name = col();
        name.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -1, 1);
        np.leftMargin = dp(11);
        line.addView(name, np);
        name.addView(label(f.getName(), 15, WHITE, dir), lp(-1, 21));
        name.addView(label(dir ? "FOLDER" : human(f.length()), 10, MUTED, false), lp(-1, 17));
        ImageView more = iconView(R.drawable.prius_ic_more, MUTED);
        more.setPadding(dp(13), dp(13), dp(13), dp(13));
        line.addView(more, lp(48, 48));
        more.setContentDescription("File actions");
        line.setOnClickListener(
                v -> {
                    if (dir) {
                        currentDir = f;
                        renderList();
                    } else openFile(Uri.fromFile(f), f.getName());
                });
        line.setOnLongClickListener(
                v -> {
                    fileMenu(f);
                    return true;
                });
        more.setOnClickListener(v -> fileMenu(f));
    }

    private void renderUsb() {
        try {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId);
            Cursor c =
                    getContentResolver()
                            .query(
                                    children,
                                    new String[] {
                                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                                        DocumentsContract.Document.COLUMN_SIZE
                                    },
                                    null,
                                    null,
                                    null);
            if (c == null) {
                empty("USB folder could not be read");
                return;
            }
            ArrayList<String[]> rows = new ArrayList<>();
            while (c.moveToNext()) {
                rows.add(
                        new String[] {
                            c.getString(0),
                            c.getString(1),
                            c.getString(2),
                            c.isNull(3) ? "0" : c.getString(3)
                        });
            }
            c.close();
            Collections.sort(
                    rows,
                    (a, b) -> {
                        boolean ad = DocumentsContract.Document.MIME_TYPE_DIR.equals(a[2]),
                                bd = DocumentsContract.Document.MIME_TYPE_DIR.equals(b[2]);
                        if (ad != bd) return ad ? -1 : 1;
                        return a[1].compareToIgnoreCase(b[1]);
                    });
            String q = search.getText().toString().trim().toLowerCase();
            int count = 0;
            for (String[] r : rows) {
                if (!q.isEmpty() && !r[1].toLowerCase().contains(q)) continue;
                addUsbRow(r);
                count++;
            }
            status.setText(count + " ITEMS · USB");
            if (count == 0) empty(q.isEmpty() ? "This USB folder is empty" : "No matching files");
        } catch (Exception e) {
            empty("USB access expired. Add the drive again.");
        }
    }

    private void addUsbRow(String[] r) {
        boolean dir = DocumentsContract.Document.MIME_TYPE_DIR.equals(r[2]);
        LinearLayout line = row();
        line.setPadding(dp(9), 0, dp(8), 0);
        LinearLayout.LayoutParams p = lp(-1, 54);
        p.bottomMargin = dp(3);
        listBox.addView(line, p);
        ImageView ico =
                iconView(
                        dir ? R.drawable.prius_ic_folder : fileIcon(r[1]),
                        dir ? AMBER : Color.rgb(133, 166, 195));
        ico.setPadding(dp(8), dp(8), dp(8), dp(8));
        ico.setBackground(shape(PANEL2, 10, 0));
        line.addView(ico, lp(36, 36));
        LinearLayout name = col();
        name.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -1, 1);
        np.leftMargin = dp(11);
        line.addView(name, np);
        name.addView(label(r[1], 15, WHITE, dir), lp(-1, 21));
        name.addView(
                label(dir ? "FOLDER" : human(Long.parseLong(r[3])), 10, MUTED, false), lp(-1, 17));
        ImageView more = iconView(R.drawable.prius_ic_more, MUTED);
        more.setPadding(dp(13), dp(13), dp(13), dp(13));
        line.addView(more, lp(48, 48));
        more.setContentDescription("File actions");
        line.setOnClickListener(
                v -> {
                    if (dir) {
                        docStack.add(treeDocId);
                        treeDocId = r[0];
                        renderList();
                    } else {
                        Uri u = DocumentsContract.buildDocumentUriUsingTree(treeUri, r[0]);
                        openFile(u, r[1]);
                    }
                });
        line.setOnLongClickListener(
                v -> {
                    usbMenu(r);
                    return true;
                });
        more.setOnClickListener(v -> usbMenu(r));
    }

    private void fileMenu(File f) {
        String[] opts = {"Open", "Copy to…", "Move to…", "Rename", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(f.getName())
                .setItems(
                        opts,
                        (d, w) -> {
                            if (w == 0) openFile(Uri.fromFile(f), f.getName());
                            if (w == 1 || w == 2) {
                                TransferItem item = new TransferItem();
                                item.file = f;
                                item.name = f.getName();
                                item.directory = f.isDirectory();
                                item.mime =
                                        item.directory
                                                ? DocumentsContract.Document.MIME_TYPE_DIR
                                                : mime(item.name);
                                chooseTransferDestination(item, w == 2);
                            }
                            if (w == 3) renameFile(f);
                            if (w == 4)
                                confirmDelete(
                                        () -> {
                                            deleteTree(f);
                                            renderList();
                                        });
                        })
                .show();
    }

    private void usbMenu(String[] r) {
        String[] opts = {"Open", "Copy to…", "Move to…", "Rename", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(r[1])
                .setItems(
                        opts,
                        (d, w) -> {
                            if (w == 0) {
                                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(r[2])) {
                                    docStack.add(treeDocId);
                                    treeDocId = r[0];
                                    renderList();
                                } else
                                    openFile(
                                            DocumentsContract.buildDocumentUriUsingTree(
                                                    treeUri, r[0]),
                                            r[1]);
                            }
                            if (w == 1 || w == 2) {
                                TransferItem item = new TransferItem();
                                item.usb = true;
                                item.docId = r[0];
                                item.name = r[1];
                                item.mime = r[2];
                                item.directory =
                                        DocumentsContract.Document.MIME_TYPE_DIR.equals(r[2]);
                                chooseTransferDestination(item, w == 2);
                            }
                            if (w == 3) renameUsb(r);
                            if (w == 4)
                                confirmDelete(
                                        () -> {
                                            try {
                                                getContentResolver()
                                                        .delete(
                                                                DocumentsContract
                                                                        .buildDocumentUriUsingTree(
                                                                                treeUri, r[0]),
                                                                null,
                                                                null);
                                                renderList();
                                            } catch (Exception e) {
                                                toast("Could not delete item");
                                            }
                                        });
                        })
                .show();
    }

    private void renameFile(File f) {
        EditText input = new EditText(this);
        input.setText(f.getName());
        new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Save",
                        (d, w) -> {
                            String n = input.getText().toString().trim();
                            if (n.isEmpty() || !f.renameTo(new File(f.getParentFile(), n)))
                                toast("Rename failed");
                            renderList();
                        })
                .show();
    }

    private void renameUsb(String[] r) {
        EditText input = new EditText(this);
        input.setText(r[1]);
        new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Save",
                        (d, w) -> {
                            try {
                                DocumentsContract.renameDocument(
                                        getContentResolver(),
                                        DocumentsContract.buildDocumentUriUsingTree(treeUri, r[0]),
                                        input.getText().toString().trim());
                                renderList();
                            } catch (Exception e) {
                                toast("Rename not supported on this drive");
                            }
                        })
                .show();
    }

    private void confirmDelete(Runnable yes) {
        new AlertDialog.Builder(this)
                .setTitle("Delete item?")
                .setMessage("This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> yes.run())
                .show();
    }

    private void deleteTree(File f) {
        if (!insideSharedStorage(f)) return;
        if (f.isDirectory()) {
            File[] a = f.listFiles();
            if (a != null) for (File c : a) deleteTree(c);
        }
        f.delete();
    }

    private void chooseTransferDestination(TransferItem item, boolean move) {
        new AlertDialog.Builder(this)
                .setTitle(move ? "Move to" : "Copy to")
                .setItems(
                        new String[] {"Internal storage", "USB drive"},
                        (d, which) -> {
                            if (which == 0) showInternalDestination(item, move);
                            else if (treeUri == null) {
                                pendingTransfer = item;
                                pendingMove = move;
                                pickUsb();
                            } else showUsbDestination(item, move);
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showInternalDestination(TransferItem item, boolean move) {
        final File[] current = {Environment.getExternalStorageDirectory()};
        LinearLayout body = col();
        TextView where = label("", 12, MUTED, false);
        where.setPadding(dp(12), dp(7), dp(12), dp(7));
        body.addView(where, lp(-1, 36));
        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams sp = lp(-1, 280);
        body.addView(scroll, sp);
        LinearLayout list = col();
        list.setPadding(dp(4), dp(3), dp(4), dp(3));
        scroll.addView(list);
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle("Choose destination")
                        .setView(body)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Use this folder", null)
                        .create();
        final Runnable[] render = {null};
        render[0] =
                () -> {
                    where.setText(current[0].getAbsolutePath());
                    list.removeAllViews();
                    File parent = current[0].getParentFile();
                    if (parent != null && insideSharedStorage(parent)) {
                        addDestinationFolder(
                                list,
                                "Parent folder",
                                () -> {
                                    current[0] = parent;
                                    render[0].run();
                                });
                    }
                    File[] children = current[0].listFiles();
                    if (children != null) {
                        java.util.Arrays.sort(
                                children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                        for (File child : children)
                            if (child.isDirectory()
                                    && !child.isHidden()
                                    && insideSharedStorage(child))
                                addDestinationFolder(
                                        list,
                                        child.getName(),
                                        () -> {
                                            current[0] = child;
                                            render[0].run();
                                        });
                    }
                };
        dialog.setOnShowListener(
                x -> {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                            .setOnClickListener(
                                    v -> {
                                        Destination dest = new Destination();
                                        dest.file = current[0];
                                        startTransfer(item, move, dest);
                                        dialog.dismiss();
                                    });
                    render[0].run();
                });
        dialog.show();
    }

    private void showUsbDestination(TransferItem item, boolean move) {
        if (treeUri == null) {
            toast("Choose a USB drive first");
            return;
        }
        final String[] current = {DocumentsContract.getTreeDocumentId(treeUri)};
        final ArrayList<String> stack = new ArrayList<>();
        LinearLayout body = col();
        TextView where = label("USB drive", 12, MUTED, false);
        where.setPadding(dp(12), dp(7), dp(12), dp(7));
        body.addView(where, lp(-1, 36));
        ScrollView scroll = new ScrollView(this);
        body.addView(scroll, lp(-1, 280));
        LinearLayout list = col();
        list.setPadding(dp(4), dp(3), dp(4), dp(3));
        scroll.addView(list);
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle("Choose USB destination")
                        .setView(body)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Use this folder", null)
                        .create();
        final Runnable[] render = {null};
        render[0] =
                () -> {
                    where.setText(
                            stack.isEmpty()
                                    ? "USB drive"
                                    : "USB folder · " + stack.size() + " levels in");
                    list.removeAllViews();
                    if (!stack.isEmpty())
                        addDestinationFolder(
                                list,
                                "Parent folder",
                                () -> {
                                    current[0] = stack.remove(stack.size() - 1);
                                    render[0].run();
                                });
                    try {
                        Uri children =
                                DocumentsContract.buildChildDocumentsUriUsingTree(
                                        treeUri, current[0]);
                        Cursor c =
                                getContentResolver()
                                        .query(
                                                children,
                                                new String[] {
                                                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                                    DocumentsContract.Document.COLUMN_MIME_TYPE
                                                },
                                                null,
                                                null,
                                                null);
                        if (c != null) {
                            ArrayList<String[]> dirs = new ArrayList<>();
                            while (c.moveToNext())
                                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2)))
                                    dirs.add(new String[] {c.getString(0), c.getString(1)});
                            c.close();
                            java.util.Collections.sort(
                                    dirs, (a, b) -> a[1].compareToIgnoreCase(b[1]));
                            for (String[] dir : dirs)
                                addDestinationFolder(
                                        list,
                                        dir[1],
                                        () -> {
                                            stack.add(current[0]);
                                            current[0] = dir[0];
                                            render[0].run();
                                        });
                        }
                    } catch (Exception e) {
                        addDestinationFolder(list, "Could not read folders", () -> {});
                    }
                };
        dialog.setOnShowListener(
                x -> {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                            .setOnClickListener(
                                    v -> {
                                        Destination dest = new Destination();
                                        dest.usb = true;
                                        dest.docId = current[0];
                                        startTransfer(item, move, dest);
                                        dialog.dismiss();
                                    });
                    render[0].run();
                });
        dialog.show();
    }

    private void addDestinationFolder(LinearLayout list, String name, Runnable click) {
        LinearLayout r = row();
        r.setPadding(dp(10), 0, dp(8), 0);
        r.setBackground(shape(PANEL2, 9, 0));
        LinearLayout.LayoutParams p = lp(-1, 48);
        p.bottomMargin = dp(4);
        list.addView(r, p);
        ImageView ico = iconView(R.drawable.prius_ic_folder, AMBER);
        r.addView(ico, lp(24, 24));
        TextView t = label(name, 12, WHITE, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -1, 1);
        tp.leftMargin = dp(9);
        r.addView(t, tp);
        ImageView arrow = iconView(R.drawable.prius_ic_forward, MUTED);
        r.addView(arrow, lp(20, 20));
        r.setOnClickListener(v -> click.run());
    }

    private boolean insideSharedStorage(File f) {
        try {
            String root = Environment.getExternalStorageDirectory().getCanonicalPath();
            String path = f.getCanonicalPath();
            return path.equals(root) || path.startsWith(root + File.separator);
        } catch (Exception e) {
            return false;
        }
    }

    private void startTransfer(TransferItem item, boolean move, Destination dest) {
        if (!item.usb && !dest.usb && item.file != null) {
            File parent = item.file.getAbsoluteFile().getParentFile();
            if (parent != null && parent.equals(dest.file.getAbsoluteFile()) && move) {
                toast("Item is already in this folder");
                return;
            }
            if (item.directory && isWithin(dest.file, item.file)) {
                toast("Choose a folder outside the item being copied");
                return;
            }
        }
        if (item.usb
                && dest.usb
                && item.directory
                && (dest.docId.equals(item.docId) || dest.docId.startsWith(item.docId + "/"))) {
            toast("Choose a folder outside the item being copied");
            return;
        }
        copyAsync(
                () -> {
                    try {
                        copyNode(item, dest, 0);
                        if (move) deleteSource(item);
                        return move ? "Moved successfully" : "Copied successfully";
                    } catch (Exception e) {
                        return "Transfer failed: "
                                + (e.getMessage() == null
                                        ? "check space and USB access"
                                        : e.getMessage());
                    }
                });
    }

    private boolean isWithin(File child, File parent) {
        try {
            return child.getCanonicalPath().startsWith(parent.getCanonicalPath() + File.separator);
        } catch (Exception e) {
            return false;
        }
    }

    private void copyNode(TransferItem item, Destination dest, int depth) throws Exception {
        if (depth > 32) throw new java.io.IOException("folder nesting is too deep");
        File source = item.file;
        if (!item.usb) {
            if (source == null || !insideSharedStorage(source))
                throw new java.io.IOException("source is outside shared storage");
        }
        String name = item.name;
        String mimeType =
                item.directory
                        ? DocumentsContract.Document.MIME_TYPE_DIR
                        : (item.mime == null ? mime(name) : item.mime);
        File targetFile = null;
        Uri targetUri = null;
        String targetDocId = null;
        if (dest.usb) {
            Uri parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, dest.docId);
            String unique = uniqueUsbName(dest.docId, name);
            targetUri =
                    DocumentsContract.createDocument(
                            getContentResolver(), parent, mimeType, unique);
            if (targetUri == null) throw new java.io.IOException("could not create item on USB");
            targetDocId = DocumentsContract.getDocumentId(targetUri);
        } else {
            if (!insideSharedStorage(dest.file) || !dest.file.isDirectory())
                throw new java.io.IOException("invalid destination folder");
            String unique = uniqueFileName(dest.file, name);
            targetFile = new File(dest.file, unique);
        }
        if (item.directory) {
            if (dest.usb) {
                Destination child = new Destination();
                child.usb = true;
                child.docId = targetDocId;
                for (TransferItem c : childrenOf(item)) copyNode(c, child, depth + 1);
            } else {
                if (!targetFile.mkdirs()) throw new java.io.IOException("could not create folder");
                Destination child = new Destination();
                child.file = targetFile;
                for (TransferItem c : childrenOf(item)) copyNode(c, child, depth + 1);
            }
        } else {
            InputStream in = null;
            OutputStream out = null;
            try {
                in =
                        item.usb
                                ? getContentResolver()
                                        .openInputStream(
                                                DocumentsContract.buildDocumentUriUsingTree(
                                                        treeUri, item.docId))
                                : new FileInputStream(source);
                out =
                        dest.usb
                                ? getContentResolver().openOutputStream(targetUri)
                                : new FileOutputStream(targetFile);
                if (in == null || out == null) throw new java.io.IOException("could not open file");
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                out.flush();
            } finally {
                if (in != null)
                    try {
                        in.close();
                    } catch (Exception ignored) {
                    }
                if (out != null)
                    try {
                        out.close();
                    } catch (Exception ignored) {
                    }
            }
        }
    }

    private ArrayList<TransferItem> childrenOf(TransferItem item) throws Exception {
        ArrayList<TransferItem> out = new ArrayList<>();
        if (item.usb) {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, item.docId);
            Cursor c =
                    getContentResolver()
                            .query(
                                    children,
                                    new String[] {
                                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                        DocumentsContract.Document.COLUMN_MIME_TYPE
                                    },
                                    null,
                                    null,
                                    null);
            if (c == null) throw new java.io.IOException("USB folder could not be read");
            while (c.moveToNext()) {
                TransferItem t = new TransferItem();
                t.usb = true;
                t.docId = c.getString(0);
                t.name = c.getString(1);
                t.mime = c.getString(2);
                t.directory = DocumentsContract.Document.MIME_TYPE_DIR.equals(t.mime);
                out.add(t);
            }
            c.close();
        } else {
            File[] list = item.file.listFiles();
            if (list == null) throw new java.io.IOException("folder could not be read");
            for (File f : list) {
                if (!insideSharedStorage(f)) continue;
                TransferItem t = new TransferItem();
                t.file = f;
                t.name = f.getName();
                t.directory = f.isDirectory();
                t.mime = t.directory ? DocumentsContract.Document.MIME_TYPE_DIR : mime(t.name);
                out.add(t);
            }
        }
        return out;
    }

    private String uniqueFileName(File folder, String name) {
        File f = new File(folder, name);
        if (!f.exists()) return name;
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name,
                ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; i < 1000; i++) {
            String n = stem + " (" + i + ")" + ext;
            if (!new File(folder, n).exists()) return n;
        }
        return System.currentTimeMillis() + "-" + name;
    }

    private String uniqueUsbName(String parentId, String name) {
        try {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
            Cursor c =
                    getContentResolver()
                            .query(
                                    children,
                                    new String[] {DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                                    null,
                                    null,
                                    null);
            java.util.HashSet<String> names = new java.util.HashSet<>();
            if (c != null) {
                while (c.moveToNext()) names.add(c.getString(0));
                c.close();
            }
            if (!names.contains(name)) return name;
            int dot = name.lastIndexOf('.');
            String stem = dot > 0 ? name.substring(0, dot) : name,
                    ext = dot > 0 ? name.substring(dot) : "";
            for (int i = 2; i < 1000; i++) {
                String n = stem + " (" + i + ")" + ext;
                if (!names.contains(n)) return n;
            }
        } catch (Exception ignored) {
        }
        return System.currentTimeMillis() + "-" + name;
    }

    private void deleteSource(TransferItem item) throws Exception {
        if (item.usb) {
            Uri uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, item.docId);
            if (!DocumentsContract.deleteDocument(getContentResolver(), uri))
                throw new java.io.IOException("copied, but could not remove source");
        } else deleteTreeChecked(item.file);
    }

    private void deleteTreeChecked(File f) throws Exception {
        if (!insideSharedStorage(f)) throw new java.io.IOException("invalid source");
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list == null) throw new java.io.IOException("could not read source folder");
            for (File c : list) deleteTreeChecked(c);
        }
        if (!f.delete()) throw new java.io.IOException("copied, but could not remove source");
    }

    private void copyAsync(final java.util.concurrent.Callable<String> c) {
        if (transferring) {
            toast("A transfer is already running");
            return;
        }
        transferring = true;
        new Thread(
                        () -> {
                            String s;
                            try {
                                s = c.call();
                            } catch (Exception e) {
                                s = "Transfer failed";
                            }
                            final String m = s;
                            handler.post(
                                    () -> {
                                        transferring = false;
                                        if (isFinishing() || isDestroyed()) return;
                                        toast(m);
                                        renderList();
                                    });
                        })
                .start();
    }

    private void openFile(Uri uri, String name) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime(name));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if ("file".equals(uri.getScheme())) {
                Uri content =
                        new Uri.Builder()
                                .scheme("content")
                                .authority(getPackageName() + ".prius.files")
                                .encodedPath(uri.getPath())
                                .build();
                i.setDataAndType(content, mime(name));
            }
            startActivity(Intent.createChooser(i, "Open with"));
        } catch (Exception e) {
            toast("No app can open this file");
        }
    }

    private String mime(String n) {
        String x = n.toLowerCase();
        if (x.endsWith(".jpg") || x.endsWith(".jpeg")) return "image/jpeg";
        if (x.endsWith(".png")) return "image/png";
        if (x.endsWith(".pdf")) return "application/pdf";
        if (x.endsWith(".mp3")) return "audio/*";
        if (x.endsWith(".mp4")) return "video/*";
        if (x.endsWith(".txt")) return "text/plain";
        return "*/*";
    }

    private int fileIcon(String n) {
        String x = n.toLowerCase();
        if (x.endsWith(".jpg") || x.endsWith(".jpeg") || x.endsWith(".png") || x.endsWith(".webp"))
            return R.drawable.prius_ic_image;
        if (x.endsWith(".mp3") || x.endsWith(".wav") || x.endsWith(".m4a"))
            return R.drawable.prius_ic_audio;
        if (x.endsWith(".mp4") || x.endsWith(".avi") || x.endsWith(".mkv"))
            return R.drawable.prius_ic_video;
        return R.drawable.prius_ic_file;
    }

    private void empty(String msg) {
        TextView t = label(msg, 13, MUTED, false);
        t.setGravity(Gravity.CENTER);
        listBox.addView(t, lp(-1, 100));
    }

    private String human(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(java.util.Locale.US, "%.0f KB", n / 1024f);
        return String.format(java.util.Locale.US, "%.1f MB", n / (1024f * 1024f));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void goUp() {
        if (usbMode) {
            if (!docStack.isEmpty()) {
                treeDocId = docStack.remove(docStack.size() - 1);
                renderList();
            } else showInternal();
        } else if (currentDir != null
                && !currentDir.equals(Environment.getExternalStorageDirectory())) {
            currentDir = currentDir.getParentFile();
            if (currentDir == null) currentDir = Environment.getExternalStorageDirectory();
            renderList();
        } else super.onBackPressed();
    }

    @Override
    public void onBackPressed() {
        goUp();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] grant) {
        super.onRequestPermissionsResult(request, permissions, grant);
        if (request == REQ_PERMISSION) {
            if (grant.length > 0 && grant[0] == PackageManager.PERMISSION_GRANTED)
                showInitialFolder();
            else {
                status.setText("PERMISSION NEEDED");
                empty("Allow storage access to browse local files");
            }
        }
    }
}
