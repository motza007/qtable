package com.pmdeveloper.qtable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QTable: Offline Photo & PDF Table to Excel (.xlsx / .csv) powered by QTensor Quad-Core AI.
 * Implements KAIZEN-008: Compact single-viewport layout, 3-Tab navigation, top-right 3-line menu
 * for secondary features, and Zoomed-Out Full-Overview Preview by default.
 */
public class MainActivity extends Activity {

    private static final int REQ_OPEN_DOCUMENT = 1001;
    private static final int REQ_CAMERA_CAPTURE = 1002;
    private static final int PRO_MAX_PDF_PAGES = 10;

    private static final int TAB_SCAN = 0;
    private static final int TAB_PREVIEW = 1;
    private static final int TAB_HISTORY = 2;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor();

    private long nativeHandle = 0L;
    private volatile boolean modelsReady = false;
    private volatile boolean isScanning = false;
    private volatile boolean isLightTheme = true;

    private int activeTab = TAB_SCAN;
    private boolean previewZoomFit = true; // KAIZEN-008: Zoomed-out overview by default

    private enum EngineState { LOADING, READY, INCOMPLETE, PREP_ERROR, LOAD_ERROR }
    private EngineState engineState = EngineState.LOADING;
    private String engineErrorDetail = "";
    private int[] engineIncompleteCodes = new int[3];

    private String getEngineStatusText() {
        switch (engineState) {
            case READY:
                return AppLang.t("OpenThai 2.2 · PP-DocLayout-M · SLANet+ พร้อมใช้งาน 100% (Offline)");
            case INCOMPLETE:
                return String.format(Locale.US,
                        AppLang.t("โหลดโมเดลไม่ครบ (text=%d, layout=%d, table=%d)"),
                        engineIncompleteCodes[0], engineIncompleteCodes[1], engineIncompleteCodes[2]);
            case PREP_ERROR:
                return AppLang.t("ไม่สามารถเตรียมโมเดล AI: ") + engineErrorDetail;
            case LOAD_ERROR:
                return AppLang.t("โหลดโมเดลไม่สำเร็จ: ") + engineErrorDetail;
            case LOADING:
            default:
                return AppLang.t("กำลังเตรียมโมเดล AI ตารางออฟไลน์ (27.5 MB)...");
        }
    }
    private String scanPhaseText = AppLang.t("กำลังวิเคราะห์โครงสร้างตาราง...");
    private int scanProgressPct = 0;
    private String scanElapsedText = "0.0s";

    private TableGrid currentGrid = null;
    private List<TableGrid> historyList = new ArrayList<>();
    private File pendingCameraFile = null;

    private LinearLayout rootWrap;
    private ProgressBar scanProgressBar;
    private TextView scanPhaseTv;
    private TextView scanTimerTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppLang.init(this);
        historyList = TableHistoryStore.loadAll(this);
        ProEntitlementManager.syncPurchasesSilently(this, this::rebuildUi);
        if (!ProEntitlementManager.isPro(this)) {
            AdMobRewardedManager.init(this);
        }
        initModelsAsync();
        rebuildUi();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (nativeHandle != 0L) {
            QTensorOcrNative.nativeCancel(nativeHandle);
        }
        aiExecutor.execute(() -> {
            if (nativeHandle != 0L) {
                QTensorOcrNative.nativeDestroy(nativeHandle);
                nativeHandle = 0L;
            }
        });
        aiExecutor.shutdown();
    }

    private void initModelsAsync() {
        aiExecutor.execute(() -> {
            try {
                if (nativeHandle == 0L) {
                    nativeHandle = QTensorOcrNative.nativeCreate(4);
                }
                if (nativeHandle == 0L) {
                    throw new IllegalStateException("nativeCreate failed");
                }
                QTableModelManager mm = new QTableModelManager(this);
                File fText = mm.ensureTextModel();
                File fLayout = mm.ensureLayoutModel();
                File fTable = mm.ensureTableModel();

                int rcText = QTensorOcrNative.nativeLoadText(nativeHandle, fText.getAbsolutePath());
                int rcLay = QTensorOcrNative.nativeLoadLayout(nativeHandle, fLayout.getAbsolutePath());
                int rcTbl = QTensorOcrNative.nativeLoadTable(nativeHandle, fTable.getAbsolutePath());

                if (rcText == 0 && rcLay == 0 && rcTbl == 0) {
                    modelsReady = true;
                    engineState = EngineState.READY;
                } else {
                    modelsReady = false;
                    engineIncompleteCodes = new int[]{rcText, rcLay, rcTbl};
                    engineState = EngineState.INCOMPLETE;
                }
            } catch (Throwable t) {
                modelsReady = false;
                engineErrorDetail = String.valueOf(t.getMessage());
                engineState = EngineState.PREP_ERROR;
            }
            mainHandler.post(this::rebuildUi);
        });
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) {
                startScanFromUri(uri, intent.getType());
            }
        }
    }

    private void pickDocumentOrImage() {
        if (isScanning) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "application/pdf"});
        startActivityForResult(intent, REQ_OPEN_DOCUMENT);
    }

    private void launchCameraCapture() {
        if (isScanning) return;
        try {
            File dir = OcrShareProvider.getSharedDir(this);
            pendingCameraFile = new File(dir, "qtable_cam_" + System.currentTimeMillis() + ".jpg");
            Uri outUri = OcrShareProvider.getUriForFile(pendingCameraFile);
            Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            cam.putExtra(MediaStore.EXTRA_OUTPUT, outUri);
            cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(cam, REQ_CAMERA_CAPTURE);
        } catch (Exception e) {
            Toast.makeText(this, AppLang.t("ไม่สามารถเปิดกล้องถ่ายภาพได้"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;
        if (requestCode == REQ_OPEN_DOCUMENT && data != null && data.getData() != null) {
            Uri uri = data.getData();
            String mime = getContentResolver().getType(uri);
            startScanFromUri(uri, mime);
        } else if (requestCode == REQ_CAMERA_CAPTURE && pendingCameraFile != null && pendingCameraFile.exists()) {
            startScanFromLocalFile(pendingCameraFile, AppLang.t("ตารางจากกล้อง"));
        }
    }

    private void startScanFromUri(Uri uri, String mimeHint) {
        boolean isPro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, isPro)) {
            ProEntitlementManager.showProUpgradeBottomSheet(
                    this, AppLang.t("สิทธิ์สแกนฟรีวันนี้ครบ ") + DailyQuotaManager.FREE_DAILY_LIMIT + AppLang.t(" ครั้งแล้ว อัปเกรดเป็น Pro เพื่อสแกนไม่จำกัด"),
                    this::rebuildUi);
            return;
        }
        if (isScanning) return;

        activeTab = TAB_SCAN;
        isScanning = true;
        scanProgressPct = 5;
        scanPhaseText = AppLang.t("กำลังนำเข้าไฟล์...");
        scanElapsedText = "0.0s";
        rebuildUi();

        final String displayName = resolveDisplayName(uri);
        final boolean looksPdf = (mimeHint != null && mimeHint.contains("pdf"))
                || displayName.toLowerCase(Locale.US).endsWith(".pdf");

        aiExecutor.execute(() -> {
            ensureModelsLoadedBlocking();
            if (!modelsReady) {
                finishScanWithError(getEngineStatusText());
                return;
            }
            long startMs = SystemClock.uptimeMillis();
            List<File> pageImages = new ArrayList<>();
            try {
                File tmpInput = copyUriToCache(uri, looksPdf ? "input_doc.pdf" : "input_img.bin");
                if (looksPdf) {
                    pageImages.addAll(renderPdfPages(tmpInput, isPro ? PRO_MAX_PDF_PAGES : 1));
                } else {
                    pageImages.add(normalizeImageToJpg(tmpInput));
                }
                if (pageImages.isEmpty()) {
                    throw new IllegalStateException(AppLang.t("ไม่พบหน้าเอกสารสำหรับประมวลผล"));
                }
                runQTensorTablePipeline(pageImages, stripExtension(displayName), startMs, isPro);
            } catch (Throwable t) {
                finishScanWithError(AppLang.t("สแกนไม่สำเร็จ: ") + t.getMessage());
            } finally {
                for (File f : pageImages) {
                    if (f != null && f.exists() && f.getParentFile() != null
                            && f.getParentFile().equals(getCacheDir())) {
                        f.delete();
                    }
                }
            }
        });
    }

    private void startScanFromLocalFile(File imageFile, String title) {
        boolean isPro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, isPro)) {
            ProEntitlementManager.showProUpgradeBottomSheet(
                    this, AppLang.t("สิทธิ์สแกนฟรีวันนี้ครบแล้ว อัปเกรดเป็น Pro เพื่อสแกนไม่จำกัด"), this::rebuildUi);
            return;
        }
        if (isScanning) return;

        activeTab = TAB_SCAN;
        isScanning = true;
        scanProgressPct = 8;
        scanPhaseText = AppLang.t("กำลังเตรียมภาพตาราง...");
        scanElapsedText = "0.0s";
        rebuildUi();

        aiExecutor.execute(() -> {
            ensureModelsLoadedBlocking();
            if (!modelsReady) {
                finishScanWithError(getEngineStatusText());
                return;
            }
            long startMs = SystemClock.uptimeMillis();
            List<File> pages = new ArrayList<>();
            try {
                pages.add(normalizeImageToJpg(imageFile));
                runQTensorTablePipeline(pages, title, startMs, isPro);
            } catch (Throwable t) {
                finishScanWithError(AppLang.t("สแกนไม่สำเร็จ: ") + t.getMessage());
            }
        });
    }

    private void ensureModelsLoadedBlocking() {
        if (modelsReady && nativeHandle != 0L) return;
        try {
            if (nativeHandle == 0L) nativeHandle = QTensorOcrNative.nativeCreate(4);
            QTableModelManager mm = new QTableModelManager(this);
            int r1 = QTensorOcrNative.nativeLoadText(nativeHandle, mm.ensureTextModel().getAbsolutePath());
            int r2 = QTensorOcrNative.nativeLoadLayout(nativeHandle, mm.ensureLayoutModel().getAbsolutePath());
            int r3 = QTensorOcrNative.nativeLoadTable(nativeHandle, mm.ensureTableModel().getAbsolutePath());
            modelsReady = (r1 == 0 && r2 == 0 && r3 == 0);
            if (modelsReady) {
                engineState = EngineState.READY;
            }
        } catch (Throwable t) {
            modelsReady = false;
            engineErrorDetail = String.valueOf(t.getMessage());
            engineState = EngineState.LOAD_ERROR;
        }
    }

    private void runQTensorTablePipeline(List<File> pageImages, String title, long startMs, boolean isPro) throws Exception {
        StringBuilder combined = new StringBuilder();
        int totalPages = pageImages.size();

        for (int p = 0; p < totalPages; p++) {
            final int pageIdx = p;
            File img = pageImages.get(p);
            String jsonStr = QTensorOcrNative.nativeRunHybridStream(
                    nativeHandle,
                    img.getAbsolutePath(),
                    0, // Turbo Zero-VLM Table Pipeline
                    2048,
                    new QTensorOcrNative.StreamCallback() {
                        @Override
                        public void onProgress(int pct, String phase) {
                            int overall = Math.max(5, Math.min(98, (pageIdx * 100 + pct) / totalPages));
                            String prefix = totalPages > 1 ? ("[" + (pageIdx + 1) + "/" + totalPages + "] ") : "";
                            String msg = prefix + (phase != null && !phase.isEmpty() ? phase : AppLang.t("กำลังแกะโครงสร้างตาราง..."));
                            String sec = String.format(Locale.US, "%.1fs", (SystemClock.uptimeMillis() - startMs) / 1000.0);
                            scanProgressPct = overall;
                            scanPhaseText = msg;
                            scanElapsedText = sec;
                            mainHandler.post(() -> {
                                if (scanProgressBar != null) scanProgressBar.setProgress(overall);
                                if (scanPhaseTv != null) scanPhaseTv.setText(msg);
                                if (scanTimerTv != null) scanTimerTv.setText(sec);
                            });
                        }

                        @Override
                        public void onPartialMarkdown(int tokens, String markdown) {}
                    });

            JSONObject obj = new JSONObject(jsonStr);
            if (!obj.optBoolean("ok", false)) {
                throw new IllegalStateException(obj.optString("error", AppLang.t("ประมวลผลตารางล้มเหลว")));
            }
            if (obj.optBoolean("cancelled", false)) {
                finishScanWithError(AppLang.t("ยกเลิกการสแกนแล้ว"));
                return;
            }
            String text = obj.optString("text", "");
            if (!text.trim().isEmpty()) {
                if (combined.length() > 0) combined.append("\n");
                combined.append(text.trim());
            }
        }

        TableGrid parsed = TableGrid.fromAiOutput(combined.toString(), title);
        DailyQuotaManager.consumeOne(this, isPro);
        TableHistoryStore.saveOrUpdate(this, parsed, isPro);
        List<TableGrid> updatedHist = TableHistoryStore.loadAll(this);

        mainHandler.post(() -> {
            isScanning = false;
            currentGrid = parsed;
            historyList = updatedHist;
            previewZoomFit = true; // Always open preview zoomed out to full overview
            activeTab = TAB_PREVIEW;
            rebuildUi();
            Toast.makeText(this, AppLang.t("แกะตารางสำเร็จ: ") + parsed.getRowCount() + "×" + parsed.getColCount(), Toast.LENGTH_SHORT).show();
        });
    }

    private void finishScanWithError(String message) {
        mainHandler.post(() -> {
            isScanning = false;
            rebuildUi();
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private File copyUriToCache(Uri uri, String name) throws IOException {
        File out = new File(getCacheDir(), name);
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(out)) {
            if (in == null) throw new IOException(AppLang.t("ไม่สามารถเปิดไฟล์ที่เลือกได้"));
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        }
        return out;
    }

    private File normalizeImageToJpg(File src) throws IOException {
        Bitmap bmp = BitmapFactory.decodeFile(src.getAbsolutePath());
        if (bmp == null) throw new IOException(AppLang.t("ไม่สามารถอ่านไฟล์ภาพได้"));
        File dst = new File(getCacheDir(), "qtable_norm_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(dst)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos);
            fos.flush();
        } finally {
            bmp.recycle();
        }
        return dst;
    }

    private List<File> renderPdfPages(File pdfFile, int maxPages) throws IOException {
        List<File> out = new ArrayList<>();
        try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(pfd)) {
            int count = Math.min(maxPages, renderer.getPageCount());
            for (int i = 0; i < count; i++) {
                try (PdfRenderer.Page page = renderer.openPage(i)) {
                    int w = Math.max(1200, page.getWidth() * 2);
                    int h = Math.max(1600, page.getHeight() * 2);
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bmp);
                    canvas.drawColor(Color.WHITE);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    File pageFile = new File(getCacheDir(), "qtable_pdf_" + i + ".jpg");
                    try (FileOutputStream fos = new FileOutputStream(pageFile)) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                    }
                    bmp.recycle();
                    out.add(pageFile);
                }
            }
        }
        return out;
    }

    private String resolveDisplayName(Uri uri) {
        String fallback = AppLang.t("ตาราง_") + new SimpleDateFormat("HHmm", Locale.US).format(new Date());
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = c.getString(idx);
                    if (n != null && !n.trim().isEmpty()) return n.trim();
                }
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    private String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return (dot > 0) ? name.substring(0, dot) : name;
    }

    // ---------------- EXPORT & SHARE ----------------

    private void exportToDownloads(boolean asXlsx) {
        if (currentGrid == null) return;
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String ext = asXlsx ? ".xlsx" : ".csv";
        String mime = asXlsx
                ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                : "text/csv";
        String fileName = "QTable_" + stamp + ext;

        try {
            OutputStream os;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                ContentResolver cr = getContentResolver();
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IOException("MediaStore insert failed");
                os = cr.openOutputStream(uri);
            } else {
                File dir = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "");
                if (!dir.exists()) dir.mkdirs();
                os = new FileOutputStream(new File(dir, fileName));
            }
            if (os == null) throw new IOException("Cannot open export stream");
            try (OutputStream out = os) {
                if (asXlsx) {
                    OcrExcelExporter.writeXlsxFromGrid(out, currentGrid, currentGrid.title);
                } else {
                    out.write(currentGrid.toCsvUtf8Bom().getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
            }
            Toast.makeText(this, AppLang.t("บันทึก ") + fileName + AppLang.t(" ใน Downloads แล้ว"), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, AppLang.t("บันทึกไฟล์ไม่สำเร็จ: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void shareExcelFile() {
        if (currentGrid == null) return;
        if (!ProEntitlementManager.requireProForShare(this)) return;
        try {
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            File outFile = new File(OcrShareProvider.getSharedDir(this), "QTable_" + stamp + ".xlsx");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                OcrExcelExporter.writeXlsxFromGrid(fos, currentGrid, currentGrid.title);
            }
            Uri uri = OcrShareProvider.getUriForFile(outFile);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, AppLang.t("แชร์ไฟล์ Excel")));
        } catch (Exception e) {
            Toast.makeText(this, AppLang.t("แชร์ไม่สำเร็จ: ") + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void copyTsvToClipboard() {
        if (currentGrid == null) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("QTable TSV", currentGrid.toTsv()));
            Toast.makeText(this, AppLang.t("คัดลอกตารางพร้อมวางใน Excel/Sheets แล้ว"), Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------- COMPACT SINGLE-VIEWPORT UI (KAIZEN-008) ----------------

    private void rebuildUi() {
        Window win = getWindow();
        if (win != null) {
            win.setStatusBarColor(isLightTheme ? 0xFFF5F5F7 : 0xFF09090B);
            win.setNavigationBarColor(isLightTheme ? 0xFFFFFFFF : 0xFF0D0E13);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                View decor = win.getDecorView();
                int flags = decor.getSystemUiVisibility();
                decor.setSystemUiVisibility(isLightTheme
                        ? (flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
                        : (flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR));
            }
        }

        int textPrimary = isLightTheme ? 0xFF0F172A : 0xFFF8FAFC;
        int textSecondary = isLightTheme ? 0xFF475569 : 0xFF94A3B8;
        boolean isPro = ProEntitlementManager.isPro(this);

        rootWrap = new LinearLayout(this);
        rootWrap.setOrientation(LinearLayout.VERTICAL);
        rootWrap.setBackground(LiquidGlass.canvasBackdrop(isLightTheme));
        int dp14 = LiquidGlass.dp(this, 14);
        int dp10 = LiquidGlass.dp(this, 10);
        int dp8 = LiquidGlass.dp(this, 8);
        rootWrap.setPadding(dp14, dp14, dp14, dp14);

        rootWrap.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = sys.top;
                bottom = sys.bottom;
            }
            v.setPadding(dp14, Math.max(dp14, top + dp8), dp14, Math.max(dp14, bottom + dp10));
            return insets;
        });

        // 1. Compact Top Bar with 3-Line Menu on Top-Right
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout logoWell = LiquidGlass.iconWell(this, R.drawable.ic_lg_excel, 38, 20, 0xFF059669, isLightTheme);
        LinearLayout.LayoutParams lwLp = new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 38), LiquidGlass.dp(this, 38));
        lwLp.rightMargin = dp10;
        logoWell.setLayoutParams(lwLp);
        topBar.addView(logoWell);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView appTitle = new TextView(this);
        appTitle.setText("QTable");
        appTitle.setTextColor(textPrimary);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17.5f);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(appTitle);

        int rem = DailyQuotaManager.getRemaining(this, isPro);
        TextView appSub = new TextView(this);
        appSub.setText(isPro ? AppLang.t("Pro ตลอดชีพ · ออฟไลน์ 100%") : AppLang.t("ฟรีวันนี้ ") + rem + "/" + DailyQuotaManager.FREE_DAILY_LIMIT + AppLang.t(" · ออฟไลน์ 100%"));
        appSub.setTextColor(textSecondary);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
        titleCol.addView(appSub);
        topBar.addView(titleCol);

        // Top-right 3-line Hamburger Menu (48dp touch target)
        FrameLayout menuBtn = LiquidGlass.vectorIconSquare(
                this, R.drawable.ic_menu, 48, 22,
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, true,
                v -> showSecondaryMenuSheet());
        menuBtn.setContentDescription(AppLang.t("เมนูเพิ่มเติม"));
        menuBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 48), LiquidGlass.dp(this, 48)));
        topBar.addView(menuBtn);
        rootWrap.addView(topBar);
        addSpacer(dp10);

        // 2. Compact 3-Tab Segmented Bar
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackground(LiquidGlass.segmentedTrack(this, 20, isLightTheme));
        int dp4 = LiquidGlass.dp(this, 4);
        tabBar.setPadding(dp4, dp4, dp4, dp4);

        tabBar.addView(buildTabPill(R.drawable.ic_scan, AppLang.t("สแกน"), activeTab == TAB_SCAN, textPrimary, textSecondary, v -> {
            activeTab = TAB_SCAN;
            rebuildUi();
        }));
        tabBar.addView(buildTabPill(R.drawable.ic_lg_excel, AppLang.t("พรีวิว"), activeTab == TAB_PREVIEW, textPrimary, textSecondary, v -> {
            if (currentGrid == null && !historyList.isEmpty()) {
                currentGrid = historyList.get(0);
            }
            activeTab = TAB_PREVIEW;
            rebuildUi();
        }));
        tabBar.addView(buildTabPill(R.drawable.ic_lg_history, AppLang.t("ประวัติ (") + historyList.size() + ")", activeTab == TAB_HISTORY, textPrimary, textSecondary, v -> {
            activeTab = TAB_HISTORY;
            rebuildUi();
        }));
        rootWrap.addView(tabBar);
        addSpacer(dp10);

        // 3. Active Tab Content (Strict Single-Viewport Discipline)
        FrameLayout bodyContainer = new FrameLayout(this);
        bodyContainer.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        if (activeTab == TAB_SCAN) {
            bodyContainer.addView(buildScanTab(textPrimary, textSecondary));
        } else if (activeTab == TAB_PREVIEW) {
            bodyContainer.addView(buildPreviewTab(textPrimary, textSecondary));
        } else {
            bodyContainer.addView(buildHistoryTab(textPrimary, textSecondary));
        }

        rootWrap.addView(bodyContainer);
        setContentView(rootWrap);
    }

    private LinearLayout buildTabPill(int iconRes, String label, boolean selected, int textPrimary, int textSecondary, View.OnClickListener onClick) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setMinimumHeight(LiquidGlass.dp(this, 44));
        if (selected) {
            pill.setBackground(LiquidGlass.segmentedThumb(this, 16, isLightTheme));
            LiquidGlass.elevate(pill, 6, 0xFF059669, isLightTheme);
        }
        pill.setLayoutParams(new LinearLayout.LayoutParams(0, LiquidGlass.dp(this, 44), 1f));
        pill.setOnClickListener(onClick);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(selected ? (isLightTheme ? 0xFF059669 : 0xFF34D399) : textSecondary);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 16), LiquidGlass.dp(this, 16));
        ivLp.rightMargin = LiquidGlass.dp(this, 6);
        iv.setLayoutParams(ivLp);
        pill.addView(iv);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        tv.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(selected ? textPrimary : textSecondary);
        pill.addView(tv);
        return pill;
    }

    private View buildScanTab(int textPrimary, int textSecondary) {
        int dp12 = LiquidGlass.dp(this, 12);
        int dp8 = LiquidGlass.dp(this, 8);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // Minimal Neutral Hairline Capture Card (single Emerald primary CTA)
        LinearLayout heroCard = buildCard(0);
        heroCard.addView(buildCardHeader(R.drawable.ic_lg_excel, AppLang.t("แปลงตารางภาพ / PDF เป็น Excel"), 0xFF059669, textPrimary));

        TextView heroDesc = new TextView(this);
        heroDesc.setText(AppLang.t("สแกนตารางราคา บิล ใบสต็อก หรือ PDF ออฟไลน์ 100%"));
        heroDesc.setTextColor(textSecondary);
        heroDesc.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        heroDesc.setLineSpacing(LiquidGlass.dp(this, 3), 1.0f);
        heroDesc.setPadding(0, dp8, 0, dp12);
        heroCard.addView(heroDesc);

        LinearLayout pickBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_lg_file, AppLang.t("เลือกภาพ หรือ PDF ตาราง"),
                0xFF059669, Color.WHITE, v -> pickDocumentOrImage());
        pickBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 52)));
        heroCard.addView(pickBtn);
        addSpacerTo(heroCard, dp12);

        LinearLayout camBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_lg_camera, AppLang.t("ถ่ายรูปตารางด้วยกล้อง"),
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> launchCameraCapture());
        camBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 52)));
        heroCard.addView(camBtn);
        col.addView(heroCard);

        // Scanning Progress Card (only visible during scan)
        if (isScanning) {
            addSpacerTo(col, dp12);
            LinearLayout progCard = buildCard(0);
            LinearLayout progHead = new LinearLayout(this);
            progHead.setOrientation(LinearLayout.HORIZONTAL);
            progHead.setGravity(Gravity.CENTER_VERTICAL);

            scanPhaseTv = new TextView(this);
            scanPhaseTv.setText(scanPhaseText);
            scanPhaseTv.setTextColor(textPrimary);
            scanPhaseTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
            scanPhaseTv.setTypeface(Typeface.DEFAULT_BOLD);
            scanPhaseTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            progHead.addView(scanPhaseTv);

            scanTimerTv = new TextView(this);
            scanTimerTv.setText(scanElapsedText);
            scanTimerTv.setTextColor(textSecondary);
            scanTimerTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
            progHead.addView(scanTimerTv);
            progCard.addView(progHead);

            scanProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            scanProgressBar.setMax(100);
            scanProgressBar.setProgress(scanProgressPct);
            LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 8));
            pbLp.topMargin = dp8;
            pbLp.bottomMargin = dp8;
            scanProgressBar.setLayoutParams(pbLp);
            progCard.addView(scanProgressBar);

            LinearLayout cancelBtn = LiquidGlass.vectorActionPill(
                    this, R.drawable.ic_close, AppLang.t("ยกเลิก"),
                    isLightTheme ? 0xFFFEE2E2 : 0xFF3F1D22, isLightTheme ? 0xFFB91C1C : 0xFFFCA5A5,
                    v -> {
                        if (nativeHandle != 0L) QTensorOcrNative.nativeCancel(nativeHandle);
                    });
            cancelBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
            progCard.addView(cancelBtn);
            col.addView(progCard);
        } else if (!historyList.isEmpty()) {
            // Single compact shortcut pill to latest scanned table
            addSpacerTo(col, dp12);
            final TableGrid latest = historyList.get(0);
            LinearLayout quickBar = new LinearLayout(this);
            quickBar.setOrientation(LinearLayout.HORIZONTAL);
            quickBar.setGravity(Gravity.CENTER_VERTICAL);
            quickBar.setBackground(LiquidGlass.surface(this, 14, isLightTheme, 0, true));
            int dp14 = LiquidGlass.dp(this, 14);
            quickBar.setPadding(dp14, dp12, dp14, dp12);
            quickBar.setOnClickListener(v -> {
                currentGrid = latest;
                previewZoomFit = true;
                activeTab = TAB_PREVIEW;
                rebuildUi();
            });

            FrameLayout qIcon = LiquidGlass.iconWell(this, R.drawable.ic_lg_history, 36, 18, 0xFF059669, isLightTheme);
            LinearLayout.LayoutParams qiLp = new LinearLayout.LayoutParams(
                    LiquidGlass.dp(this, 36), LiquidGlass.dp(this, 36));
            qiLp.rightMargin = LiquidGlass.dp(this, 10);
            qIcon.setLayoutParams(qiLp);
            quickBar.addView(qIcon);

            LinearLayout qCol = new LinearLayout(this);
            qCol.setOrientation(LinearLayout.VERTICAL);
            qCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView qTitle = new TextView(this);
            qTitle.setText(AppLang.t("ล่าสุด: ") + latest.title);
            qTitle.setTextColor(textPrimary);
            qTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
            qTitle.setTypeface(Typeface.DEFAULT_BOLD);
            qTitle.setSingleLine(true);
            qTitle.setEllipsize(TextUtils.TruncateAt.END);
            qCol.addView(qTitle);

            TextView qMeta = new TextView(this);
            qMeta.setText(latest.getRowCount() + "×" + latest.getColCount() + AppLang.t(" ช่อง · แตะเพื่อดูพรีวิวภาพรวม"));
            qMeta.setTextColor(textSecondary);
            qMeta.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
            qCol.addView(qMeta);
            quickBar.addView(qCol);
            col.addView(quickBar);
        }

        return col;
    }

    private View buildPreviewTab(int textPrimary, int textSecondary) {
        int dp8 = LiquidGlass.dp(this, 8);
        int dp10 = LiquidGlass.dp(this, 10);
        if (currentGrid == null) {
            LinearLayout emptyCard = buildCard(0);
            emptyCard.addView(buildCardHeader(R.drawable.ic_lg_excel, AppLang.t("ยังไม่มีตารางพรีวิว"), 0xFF059669, textPrimary));
            TextView tv = new TextView(this);
            tv.setText(AppLang.t("เลือกภาพหรือ PDF จากแท็บ \"สแกน\" เพื่อดูตารางภาพรวมทั้งหมดที่นี่"));
            tv.setTextColor(textSecondary);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
            tv.setPadding(0, dp8, 0, dp10);
            emptyCard.addView(tv);
            LinearLayout goScan = LiquidGlass.vectorActionPill(
                    this, R.drawable.ic_scan, AppLang.t("ไปหน้าสแกน"), 0xFF059669, Color.WHITE,
                    v -> { activeTab = TAB_SCAN; rebuildUi(); });
            goScan.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 52)));
            emptyCard.addView(goScan);
            return emptyCard;
        }

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        // Minimal Neutral Hairline Preview Card (1 viewport + vector icon controls)
        LinearLayout card = buildCard(0);
        card.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        titleCol.setOnClickListener(v -> showRenameDialog());

        TextView titleTv = new TextView(this);
        titleTv.setText(currentGrid.title);
        titleTv.setTextColor(textPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(titleTv);

        String sumStr = currentGrid.computeBestNumericSummary();
        String meta = currentGrid.getRowCount() + "×" + currentGrid.getColCount()
                + (previewZoomFit ? AppLang.t(" · ภาพรวม") : AppLang.t(" · ซูม 100%"))
                + (sumStr.isEmpty() ? "" : " · " + sumStr);
        TextView metaTv = new TextView(this);
        metaTv.setText(meta);
        metaTv.setTextColor(sumStr.isEmpty() ? textSecondary : (isLightTheme ? 0xFF059669 : 0xFF34D399));
        metaTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
        metaTv.setSingleLine(true);
        metaTv.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(metaTv);
        headRow.addView(titleCol);

        // Vector Icon Toggle: Fit Overview vs 100% Zoom (44dp easy tap)
        FrameLayout zoomBtn = LiquidGlass.vectorIconSquare(
                this, R.drawable.ic_zoom_fit, 44, 20,
                previewZoomFit ? (isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B) : 0xFF059669,
                previewZoomFit ? textPrimary : Color.WHITE,
                true, v -> {
                    previewZoomFit = !previewZoomFit;
                    rebuildUi();
                });
        zoomBtn.setContentDescription(AppLang.t("สลับมุมมองภาพรวมหรือซูม 100%"));
        zoomBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 44), LiquidGlass.dp(this, 44)));
        headRow.addView(zoomBtn);
        headRow.addView(hGap(8));

        // Vector Icon Tools Menu: +Row, +Col, Clean, Copy TSV, Rename (44dp easy tap)
        FrameLayout toolsBtn = LiquidGlass.vectorIconSquare(
                this, R.drawable.ic_plus, 44, 20,
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, true,
                v -> showGridToolsDialog());
        toolsBtn.setContentDescription(AppLang.t("เครื่องมือแก้ไขตาราง"));
        toolsBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 44), LiquidGlass.dp(this, 44)));
        headRow.addView(toolsBtn);
        card.addView(headRow);

        addSpacerTo(card, dp8);

        // Bounded Scrollable Table Preview Box
        ScrollView vScroll = new ScrollView(this);
        vScroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        vScroll.setFillViewport(true);

        TableLayout table = buildTableGridView(textPrimary);
        if (previewZoomFit) {
            vScroll.addView(table);
        } else {
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.addView(table);
            vScroll.addView(hsv);
        }
        card.addView(vScroll);

        TextView hintTv = new TextView(this);
        hintTv.setText(AppLang.t("แตะที่ช่องเพื่อแก้ไข · แตะไอคอนกรอบมุมขวาเพื่อซูม 100%"));
        hintTv.setTextColor(textSecondary);
        hintTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11f);
        hintTv.setPadding(0, LiquidGlass.dp(this, 6), 0, dp8);
        card.addView(hintTv);

        // Export Bar pinned directly at bottom of Preview Card (1 Emerald primary CTA + clean neutral secondary)
        LinearLayout exportRow = new LinearLayout(this);
        exportRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout xlsxBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_save, AppLang.t("บันทึก Excel"), 0xFF059669, Color.WHITE, v -> exportToDownloads(true));
        xlsxBtn.setLayoutParams(new LinearLayout.LayoutParams(0, LiquidGlass.dp(this, 52), 1.2f));
        exportRow.addView(xlsxBtn);
        exportRow.addView(hGap(8));

        LinearLayout csvBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_lg_file, "CSV",
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> exportToDownloads(false));
        csvBtn.setLayoutParams(new LinearLayout.LayoutParams(0, LiquidGlass.dp(this, 52), 0.7f));
        exportRow.addView(csvBtn);
        exportRow.addView(hGap(8));

        LinearLayout shareBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_share, AppLang.t("แชร์"),
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> shareExcelFile());
        shareBtn.setLayoutParams(new LinearLayout.LayoutParams(0, LiquidGlass.dp(this, 52), 0.8f));
        exportRow.addView(shareBtn);
        card.addView(exportRow);

        container.addView(card);
        return container;
    }

    private TableLayout buildTableGridView(int textPrimary) {
        TableLayout table = new TableLayout(this);
        int cellBorder = isLightTheme ? 0xFFCBD5E1 : 0xFF334155;
        int hdrBg = isLightTheme ? 0xFFEFF6FF : 0xFF1E293B;
        int cellBg = isLightTheme ? 0xFFFFFFFF : 0xFF11131A;

        int cols = Math.max(1, currentGrid.getColCount());
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int availableWidthPx = Math.max(240, dm.widthPixels - LiquidGlass.dp(this, 64));
        int fitColWidthPx = Math.max(LiquidGlass.dp(this, 24), availableWidthPx / cols);

        float textSizeDp;
        int padH;
        int padV;
        if (previewZoomFit) {
            table.setShrinkAllColumns(true);
            table.setStretchAllColumns(true);
            if (cols >= 8) textSizeDp = 8.0f;
            else if (cols >= 5) textSizeDp = 9.5f;
            else textSizeDp = 11.0f;
            padH = LiquidGlass.dp(this, 4);
            padV = LiquidGlass.dp(this, 5);
        } else {
            textSizeDp = 13.0f;
            padH = LiquidGlass.dp(this, 10);
            padV = LiquidGlass.dp(this, 9);
        }

        for (int r = 0; r < currentGrid.getRowCount(); r++) {
            final int rowIdx = r;
            boolean isHdr = currentGrid.firstRowHeader && r == 0;
            TableRow tr = new TableRow(this);
            for (int c = 0; c < cols; c++) {
                final int colIdx = c;
                TextView cellTv = new TextView(this);
                String val = currentGrid.getCell(r, c);
                cellTv.setText(val.isEmpty() ? " " : val);
                cellTv.setTextColor(textPrimary);
                cellTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, textSizeDp);
                cellTv.setTypeface(isHdr ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                cellTv.setPadding(padH, padV, padH, padV);
                cellTv.setGravity(Gravity.CENTER_VERTICAL);

                if (previewZoomFit) {
                    cellTv.setMaxLines(2);
                    cellTv.setEllipsize(TextUtils.TruncateAt.END);
                    cellTv.setMinHeight(LiquidGlass.dp(this, 28));
                    TableRow.LayoutParams clp = new TableRow.LayoutParams(fitColWidthPx, TableRow.LayoutParams.MATCH_PARENT);
                    cellTv.setLayoutParams(clp);
                } else {
                    cellTv.setMinWidth(LiquidGlass.dp(this, 88));
                    cellTv.setMaxWidth(LiquidGlass.dp(this, 220));
                    cellTv.setMinHeight(LiquidGlass.dp(this, 44));
                    TableRow.LayoutParams clp = new TableRow.LayoutParams(
                            TableRow.LayoutParams.WRAP_CONTENT, TableRow.LayoutParams.MATCH_PARENT);
                    cellTv.setLayoutParams(clp);
                }

                GradientDrawable cellBgDr = new GradientDrawable();
                cellBgDr.setColor(isHdr ? hdrBg : cellBg);
                cellBgDr.setStroke(1, cellBorder);
                cellTv.setBackground(cellBgDr);
                cellTv.setOnClickListener(v -> showEditCellDialog(rowIdx, colIdx));
                tr.addView(cellTv);
            }
            table.addView(tr);
        }
        return table;
    }

    private View buildHistoryTab(int textPrimary, int textSecondary) {
        int dp8 = LiquidGlass.dp(this, 8);
        LinearLayout card = buildCard(0);
        card.addView(buildCardHeader(R.drawable.ic_lg_history, AppLang.t("ประวัติตารางทั้งหมด (") + historyList.size() + ")", 0xFF059669, textPrimary));

        if (historyList.isEmpty()) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText(AppLang.t("ยังไม่มีตารางที่บันทึก ลองสแกนจากแท็บ \"สแกน\""));
            emptyTv.setTextColor(textSecondary);
            emptyTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
            emptyTv.setPadding(0, dp8, 0, 0);
            card.addView(emptyTv);
            return card;
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.US);

        for (TableGrid item : historyList) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(LiquidGlass.dp(this, 56));
            row.setPadding(0, dp8, 0, dp8);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setGravity(Gravity.CENTER_VERTICAL);
            textCol.setMinimumHeight(LiquidGlass.dp(this, 56));
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            textCol.setOnClickListener(v -> {
                currentGrid = item;
                previewZoomFit = true;
                activeTab = TAB_PREVIEW;
                rebuildUi();
            });

            TextView t1 = new TextView(this);
            t1.setText(item.title);
            t1.setTextColor(textPrimary);
            t1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            t1.setSingleLine(true);
            t1.setEllipsize(TextUtils.TruncateAt.END);
            textCol.addView(t1);

            TextView t2 = new TextView(this);
            t2.setText(item.getRowCount() + "×" + item.getColCount() + " · " + sdf.format(new Date(item.updatedAtMs)));
            t2.setTextColor(textSecondary);
            t2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
            textCol.addView(t2);
            row.addView(textCol);

            FrameLayout delBtn = LiquidGlass.vectorIconSquare(
                    this, R.drawable.ic_close, 48, 18,
                    isLightTheme ? 0xFFF1F5F9 : 0xFF1E293B, textSecondary, true, v -> {
                        TableHistoryStore.deleteById(this, item.id);
                        historyList = TableHistoryStore.loadAll(this);
                        if (currentGrid != null && item.id.equals(currentGrid.id)) {
                            currentGrid = null;
                        }
                        rebuildUi();
                    });
            delBtn.setContentDescription(AppLang.t("ลบประวัติตาราง"));
            delBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    LiquidGlass.dp(this, 48), LiquidGlass.dp(this, 48)));
            row.addView(delBtn);
            listCol.addView(row);
        }
        sv.addView(listCol);
        card.addView(sv);
        return card;
    }

    /** Secondary menu triggered by top-right 3-line hamburger icon (KAIZEN-008). */
    private void showSecondaryMenuSheet() {
        int dp16 = LiquidGlass.dp(this, 16);
        int dp12 = LiquidGlass.dp(this, 12);
        int dp8 = LiquidGlass.dp(this, 8);
        int textPrimary = isLightTheme ? 0xFF0F172A : 0xFFF8FAFC;
        int textSecondary = isLightTheme ? 0xFF475569 : 0xFF94A3B8;
        boolean isPro = ProEntitlementManager.isPro(this);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(LiquidGlass.modalSurface(this, 24, isLightTheme));
        LiquidGlass.elevate(body, 14, 0xFF059669, isLightTheme);
        body.setPadding(dp16, dp16, dp16, dp16);

        body.addView(buildCardHeader(R.drawable.ic_menu, AppLang.t("เมนูเพิ่มเติม & ตั้งค่า"), 0xFF059669, textPrimary));
        addSpacerTo(body, dp12);

        final AlertDialog[] dlgRef = new AlertDialog[1];

        // 1. Theme Switch
        LinearLayout themeBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_theme_moon,
                isLightTheme ? AppLang.t("สลับเป็นธีม Carbon Dark") : AppLang.t("สลับเป็นธีม Ceramic Light"),
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> {
                    isLightTheme = !isLightTheme;
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                    rebuildUi();
                });
        themeBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
        body.addView(themeBtn);
        addSpacerTo(body, dp8);

        // 1b. Language Switcher (EN / TH)
        final boolean thNow = AppLang.isThai(this);
        LinearLayout langBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_language,
                thNow ? "Language: ไทย  →  English" : "Language: English  →  ไทย",
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> {
                    AppLang.set(this, !thNow);
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                    rebuildUi();
                });
        langBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
        body.addView(langBtn);
        addSpacerTo(body, dp8);

        // 2. Watch Ad + Pro Upgrade / Status
        if (!isPro) {
            LinearLayout adBtn = LiquidGlass.vectorActionPill(
                    this, R.drawable.ic_play, AppLang.t("ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี"),
                    isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> {
                        if (dlgRef[0] != null) dlgRef[0].dismiss();
                        AdMobRewardedManager.show(this, this::rebuildUi);
                    });
            adBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
            body.addView(adBtn);
            addSpacerTo(body, dp8);

            LinearLayout proBtn = LiquidGlass.vectorActionPill(
                    this, R.drawable.ic_crown, AppLang.t("ปลดล็อก QTable Pro (") + ProEntitlementManager.getDisplayPrice(this) + AppLang.t(" ตลอดชีพ)"),
                    0xFF059669, Color.WHITE, v -> {
                        if (dlgRef[0] != null) dlgRef[0].dismiss();
                        ProEntitlementManager.showProUpgradeBottomSheet(
                                this, AppLang.t("ปลดล็อกสแกนไม่จำกัด + PDF 10 หน้า + แชร์ Excel ทันที"), this::rebuildUi);
                    });
            proBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
            body.addView(proBtn);
            addSpacerTo(body, dp8);
        }

        // 3. Restore Purchase
        LinearLayout restoreBtn = LiquidGlass.vectorActionPill(
                this, R.drawable.ic_crown, AppLang.t("กู้คืนสิทธิ์การซื้อ (Restore Purchase)"),
                isLightTheme ? 0xFFE2E8F0 : 0xFF1E293B, textPrimary, v -> {
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                    ProEntitlementManager.restorePurchases(this, this::rebuildUi, null);
                });
        restoreBtn.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LiquidGlass.dp(this, 48)));
        body.addView(restoreBtn);
        addSpacerTo(body, dp12);

        // 4. Offline Engine Status & Privacy Card inside Menu (calm neutral hairline)
        LinearLayout engBox = buildCard(0);
        engBox.addView(buildCardHeader(R.drawable.ic_lg_cpu, AppLang.t("สถานะเครื่องยนต์ออฟไลน์"), 0xFF059669, textPrimary));
        TextView engTv = new TextView(this);
        engTv.setText(getEngineStatusText() + AppLang.t("\nข้อมูลและภาพทั้งหมดประมวลผลในเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์"));
        engTv.setTextColor(textSecondary);
        engTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
        engTv.setLineSpacing(LiquidGlass.dp(this, 3), 1.0f);
        engTv.setPadding(0, dp8, 0, 0);
        engBox.addView(engTv);
        body.addView(engBox);

        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp12, dp8, dp12, dp16);
        wrap.addView(body);

        AlertDialog dlg = new AlertDialog.Builder(this).setView(wrap).create();
        dlgRef[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            Window w = dlg.getWindow();
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void showGridToolsDialog() {
        if (currentGrid == null) return;
        String[] items = new String[]{
                AppLang.t("เพิ่มแถวใหม่ (+ แถว)"),
                AppLang.t("เพิ่มคอลัมน์ใหม่ (+ คอลัมน์)"),
                AppLang.t("ลบแถวว่างทั้งหมด"),
                AppLang.t("คัดลอกตาราง (TSV สำหรับ Sheets/Excel)"),
                AppLang.t("เปลี่ยนชื่อตาราง")
        };
        new AlertDialog.Builder(this)
                .setTitle(AppLang.t("เครื่องมือแก้ไขตาราง"))
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        currentGrid.addRow();
                        saveGridSilent();
                        rebuildUi();
                    } else if (which == 1) {
                        currentGrid.addColumn();
                        saveGridSilent();
                        rebuildUi();
                    } else if (which == 2) {
                        int removed = currentGrid.removeEmptyRows();
                        saveGridSilent();
                        rebuildUi();
                        Toast.makeText(this, AppLang.t("ลบแถวว่าง ") + removed + AppLang.t(" แถว"), Toast.LENGTH_SHORT).show();
                    } else if (which == 3) {
                        copyTsvToClipboard();
                    } else if (which == 4) {
                        showRenameDialog();
                    }
                })
                .setNegativeButton(AppLang.t("ปิด"), null)
                .show();
    }

    private void showEditCellDialog(int rowIdx, int colIdx) {
        if (currentGrid == null) return;
        EditText et = new EditText(this);
        et.setText(currentGrid.getCell(rowIdx, colIdx));
        et.setSelection(et.getText().length());
        int pad = LiquidGlass.dp(this, 16);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(et);

        new AlertDialog.Builder(this)
                .setTitle(AppLang.t("แก้ไขช่อง (") + (rowIdx + 1) + ", " + (colIdx + 1) + ")")
                .setView(box)
                .setPositiveButton(AppLang.t("บันทึก"), (d, w) -> {
                    currentGrid.setCell(rowIdx, colIdx, et.getText().toString());
                    saveGridSilent();
                    rebuildUi();
                })
                .setNeutralButton(AppLang.t("ลบแถวนี้"), (d, w) -> {
                    currentGrid.deleteRow(rowIdx);
                    saveGridSilent();
                    rebuildUi();
                })
                .setNegativeButton(AppLang.t("ยกเลิก"), null)
                .show();
    }

    private void showRenameDialog() {
        if (currentGrid == null) return;
        EditText et = new EditText(this);
        et.setText(currentGrid.title);
        et.setSelection(et.getText().length());
        int pad = LiquidGlass.dp(this, 16);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(et);

        new AlertDialog.Builder(this)
                .setTitle(AppLang.t("ตั้งชื่อตาราง"))
                .setView(box)
                .setPositiveButton(AppLang.t("ตกลง"), (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (!n.isEmpty()) {
                        currentGrid.title = n;
                        saveGridSilent();
                        rebuildUi();
                    }
                })
                .setNegativeButton(AppLang.t("ยกเลิก"), null)
                .show();
    }

    private void saveGridSilent() {
        if (currentGrid == null) return;
        TableHistoryStore.saveOrUpdate(this, currentGrid, ProEntitlementManager.isPro(this));
        historyList = TableHistoryStore.loadAll(this);
    }

    private LinearLayout buildCard(int accentTint) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LiquidGlass.surface(this, 18, isLightTheme, accentTint, false));
        int dp14 = LiquidGlass.dp(this, 14);
        card.setPadding(dp14, dp14, dp14, dp14);
        return card;
    }

    private LinearLayout buildCardHeader(int iconRes, String title, int tint, int textColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout well = LiquidGlass.iconWell(this, iconRes, 34, 17, tint, isLightTheme);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                LiquidGlass.dp(this, 34), LiquidGlass.dp(this, 34));
        wLp.rightMargin = LiquidGlass.dp(this, 10);
        well.setLayoutParams(wLp);
        row.addView(well);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(tv);
        return row;
    }

    private void addSpacer(int heightPx) {
        addSpacerTo(rootWrap, heightPx);
    }

    private void addSpacerTo(LinearLayout target, int heightPx) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, heightPx));
        target.addView(v);
    }

    private View hGap(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(LiquidGlass.dp(this, dp), 1));
        return v;
    }
}
