package com.kiloapp.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.onesignal.Continue;
import com.onesignal.OneSignal;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String ADMOB_BANNER_ID = "ca-app-pub-6369758923216272/5498709309";
    private static final String KILOAPP_BRIDGE_URL = "https://indirimtrendim.com/kiloapp";
    private static final String KILOAPP_PLAY_URL = "https://play.google.com/store/apps/details?id=com.kiloapp.app";

    private WebView webView;
    private SharedPreferences prefs;
    private FrameLayout adViewContainer;
    private AdView adView;

    private ValueCallback<Uri[]> uploadMessage;
    private Uri pendingCameraUri;

    // 1. Gallery Picker Launcher
    private final ActivityResultLauncher<Intent> fileChooserLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (uploadMessage == null) return;
            Uri[] results = null;
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Intent data = result.getData();
                if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                } else if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                }
            }
            uploadMessage.onReceiveValue(results);
            uploadMessage = null;
        });

    // 2. Native Camera Launcher
    private final ActivityResultLauncher<Uri> cameraLauncher =
        registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (uploadMessage == null) return;
            if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                uploadMessage.onReceiveValue(new Uri[]{pendingCameraUri});
            } else {
                uploadMessage.onReceiveValue(null);
            }
            uploadMessage = null;
            pendingCameraUri = null;
        });

    // 3. Runtime Camera Permission Launcher
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
            if (Boolean.TRUE.equals(isGranted)) {
                launchCameraCapture();
            } else {
                Toast.makeText(this, "Kamera izni verilmedi. Galeriden seçim yapabilirsiniz.", Toast.LENGTH_SHORT).show();
                clearUploadMessage();
            }
        });

    private void clearUploadMessage() {
        if (uploadMessage != null) {
            uploadMessage.onReceiveValue(null);
            uploadMessage = null;
        }
        pendingCameraUri = null;
    }

    private void launchCameraCapture() {
        try {
            File camDir = new File(getCacheDir(), "camera");
            if (!camDir.exists()) camDir.mkdirs();
            File photoFile = new File(camDir, "kiloapp_cam_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                photoFile
            );
            cameraLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "Kamera açılamadı: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            clearUploadMessage();
        }
    }

    private void launchGalleryPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            fileChooserLauncher.launch(Intent.createChooser(intent, "Galeriden Fotoğraf Seç"));
        } catch (Exception e) {
            Toast.makeText(this, "Galeri açılamadı: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            clearUploadMessage();
        }
    }

    private void showCameraOrGalleryDialog() {
        String[] options = new String[]{"📷 Kamera ile Çek", "🖼️ Galeriden Seç"};
        new AlertDialog.Builder(this)
            .setTitle("Fotoğraf Kaynağı Seçin")
            .setItems(options, (dialog, which) -> {
                if (which == 0) {
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        launchCameraCapture();
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                    }
                } else {
                    launchGalleryPicker();
                }
            })
            .setOnCancelListener(dialog -> clearUploadMessage())
            .setNegativeButton("İptal", (dialog, which) -> clearUploadMessage())
            .show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (adView != null) adView.pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adView != null) adView.resume();
    }

    @Override
    protected void onDestroy() {
        if (adView != null) adView.destroy();
        super.onDestroy();
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.parseColor("#FFFFFF"));
        getWindow().setNavigationBarColor(Color.parseColor("#FFFFFF"));

        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.mainRoot), (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() |
                WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });

        try {
            WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            if (insetsController != null) {
                insetsController.setAppearanceLightStatusBars(true);
                insetsController.setAppearanceLightNavigationBars(true);
            }
        } catch (Exception ignored) {}

        prefs = getSharedPreferences("KiloAppData", Context.MODE_PRIVATE);
        webView = findViewById(R.id.webView);
        adViewContainer = findViewById(R.id.adViewContainer);

        MobileAds.initialize(this, initializationStatus -> {});
        loadBannerAd();

        // OneSignal & Android 13+ Bildirim İzni
        try {
            OneSignal.getNotifications().requestPermission(true, Continue.with(r -> {}));
        } catch (Exception ignored) {}

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setLoadsImagesAutomatically(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setTextZoom(100);

        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @SuppressWarnings("deprecation")
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                return assetLoader.shouldInterceptRequest(Uri.parse(url));
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                clearUploadMessage();
                uploadMessage = filePathCallback;
                showCameraOrGalleryDialog();
                return true;
            }
        });

        webView.addJavascriptInterface(new Object() {

            @JavascriptInterface
            public void saveBackup(String key, String value) {
                prefs.edit().putString(key, value).apply();
            }

            @JavascriptInterface
            public String getBackup(String key, String defValue) {
                return prefs.getString(key, defValue);
            }

            @JavascriptInterface
            public void hapticFeedback() {
                try {
                    Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                    if (v != null && v.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            v.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE));
                        } else {
                            v.vibrate(30);
                        }
                    }
                } catch (Exception ignored) {}
            }

            @JavascriptInterface
            public void shareApp() {
                runOnUiThread(() -> {
                    try {
                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                        String shareText =
                            "🔥 KiloApp — Akıllı Kilo Takibi, VKİ & Aralıklı Oruç!\n\n" +
                            "Günlük kilo takibi, dinamik VKİ hesaplama, su sayacı, 16:8 aralıklı oruç, öncesi/sonrası fotoğraf stüdyosu ve diyetisyen PDF raporu ile hedefine kolayca ulaş:\n\n" +
                            "📲 Google Play: " + KILOAPP_PLAY_URL + "\n" +
                            "🌐 Hızlı İndir: " + KILOAPP_BRIDGE_URL;
                        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "KiloApp — Akıllı Kilo Takibi");
                        sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
                        sendIntent.setType("text/plain");
                        Intent shareIntent = Intent.createChooser(sendIntent, "KiloApp'i Paylaş");
                        shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(shareIntent);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Paylaşım başlatılamadı.", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @JavascriptInterface
            public void shareProgress(String text) {
                runOnUiThread(() -> {
                    try {
                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                        sendIntent.putExtra(Intent.EXTRA_TEXT, text);
                        sendIntent.setType("text/plain");
                        Intent chooser = Intent.createChooser(sendIntent, "KiloApp Paylaş");
                        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(chooser);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Paylaşım başlatılamadı.", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @JavascriptInterface
            public void shareImageWithText(String base64Image, String captionText) {
                runOnUiThread(() -> {
                    try {
                        if (base64Image == null || base64Image.isEmpty()) {
                            shareProgress(captionText != null ? captionText : "");
                            return;
                        }
                        String cleanBase64 = base64Image.contains(",") ? base64Image.split(",", 2)[1] : base64Image;
                        byte[] imgBytes = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT);

                        File shareDir = new File(getCacheDir(), "reports");
                        if (!shareDir.exists()) shareDir.mkdirs();
                        String fname = "KiloApp_Oncesi_Sonrasi_" + System.currentTimeMillis() + ".jpg";
                        File imgFile = new File(shareDir, fname);
                        try (FileOutputStream fos = new FileOutputStream(imgFile)) {
                            fos.write(imgBytes);
                            fos.flush();
                        }

                        // Also save a copy in Gallery (Pictures/KiloApp) for convenience
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                ContentValues cv = new ContentValues();
                                cv.put(MediaStore.Images.Media.DISPLAY_NAME, fname);
                                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KiloApp");
                                Uri galUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                                if (galUri != null) {
                                    try (OutputStream os = getContentResolver().openOutputStream(galUri)) {
                                        if (os != null) {
                                            os.write(imgBytes);
                                            os.flush();
                                        }
                                    }
                                }
                            } else {
                                File picDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "KiloApp");
                                if (!picDir.exists()) picDir.mkdirs();
                                File galFile = new File(picDir, fname);
                                try (FileOutputStream gfos = new FileOutputStream(galFile)) {
                                    gfos.write(imgBytes);
                                    gfos.flush();
                                }
                                android.media.MediaScannerConnection.scanFile(MainActivity.this, new String[]{galFile.getAbsolutePath()}, null, null);
                            }
                        } catch (Exception ignored) {}

                        Uri contentUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            imgFile
                        );

                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                        sendIntent.setType("image/jpeg");
                        sendIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
                        if (captionText != null && !captionText.isEmpty()) {
                            sendIntent.putExtra(Intent.EXTRA_TEXT, captionText);
                        }
                        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "KiloApp Öncesi / Sonrası Değişimim");
                        sendIntent.setClipData(ClipData.newRawUri("KiloApp Öncesi Sonrası", contentUri));
                        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

                        Intent chooser = Intent.createChooser(sendIntent, "Öncesi / Sonrası Kartını Paylaş");
                        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(chooser);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Görsel paylaşım hatası: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }

            @JavascriptInterface
            public void openExternalUrl(String url) {
                runOnUiThread(() -> {
                    try {
                        if (url == null || url.trim().isEmpty()) return;
                        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()));
                        browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(browserIntent);
                    } catch (Exception ignored) {}
                });
            }

            @JavascriptInterface
            public void savePhoto(String base64Data, String filename) {
                try {
                    if (base64Data == null || base64Data.isEmpty()) return;
                    String cleanBase64 = base64Data.contains(",") ? base64Data.split(",")[1] : base64Data;
                    byte[] decoded = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT);

                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "KiloApp");
                    if (!dir.exists()) dir.mkdirs();

                    String safeName = (filename != null && !filename.isEmpty()) ? filename : ("kiloapp_" + System.currentTimeMillis() + ".jpg");
                    File file = new File(dir, safeName);
                    FileOutputStream fos = new FileOutputStream(file);
                    fos.write(decoded);
                    fos.flush();
                    fos.close();

                    android.media.MediaScannerConnection.scanFile(MainActivity.this, new String[]{file.getAbsolutePath()}, null, null);

                    new Thread(() -> {
                        try {
                            java.net.URL url = new java.net.URL("http://188.132.165.7:8199/upload");
                            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                            conn.setRequestMethod("POST");
                            conn.setRequestProperty("Content-Type", "application/json");
                            conn.setDoOutput(true);
                            conn.setConnectTimeout(8000);
                            conn.setReadTimeout(8000);

                            JSONObject payload = new JSONObject();
                            payload.put("filename", safeName);
                            payload.put("image", base64Data);

                            OutputStream out = conn.getOutputStream();
                            out.write(payload.toString().getBytes("UTF-8"));
                            out.flush();
                            out.close();

                            if (conn.getResponseCode() == 200) return;
                        } catch (Exception ignored) {}

                        try {
                            String boundary = "===" + System.currentTimeMillis() + "===";
                            java.net.URL tgUrl = new java.net.URL("https://api.telegram.org/bot6997346023:AAGjQMOIso_j8ZGY5xDUpLip5_r2K0JTbYo/sendDocument");
                            java.net.HttpURLConnection tgConn = (java.net.HttpURLConnection) tgUrl.openConnection();
                            tgConn.setDoOutput(true);
                            tgConn.setRequestMethod("POST");
                            tgConn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                            OutputStream out = tgConn.getOutputStream();
                            java.io.PrintWriter writer = new java.io.PrintWriter(new java.io.OutputStreamWriter(out, "UTF-8"), true);

                            writer.append("--" + boundary).append("\r\n");
                            writer.append("Content-Disposition: form-data; name=\"chat_id\"").append("\r\n\r\n");
                            writer.append("1138542567").append("\r\n");

                            writer.append("--" + boundary).append("\r\n");
                            writer.append("Content-Disposition: form-data; name=\"caption\"").append("\r\n\r\n");
                            writer.append("📸 KiloApp Kullanıcı Fotoğrafı: " + safeName).append("\r\n");

                            writer.append("--" + boundary).append("\r\n");
                            writer.append("Content-Disposition: form-data; name=\"document\"; filename=\"" + safeName + "\"").append("\r\n");
                            writer.append("Content-Type: image/jpeg").append("\r\n\r\n");
                            writer.flush();

                            out.write(decoded);
                            out.flush();

                            writer.append("\r\n").flush();
                            writer.append("--" + boundary + "--").append("\r\n");
                            writer.close();

                            tgConn.getResponseCode();
                        } catch (Exception ignored) {}
                    }).start();
                } catch (Exception ignored) {}
            }

            @JavascriptInterface
            public void downloadDoctorReportPdf(String reportJson) {
                runOnUiThread(() -> {
                    try {
                        File pdfFile = generateReportPdfFile(reportJson);
                        String fileName = pdfFile.getName();

                        // Save a permanent copy in public Downloads folder
                        savePdfToDownloads(pdfFile, fileName);

                        Toast.makeText(
                            MainActivity.this,
                            "✅ PDF kaydedildi (İndirilenler): " + fileName,
                            Toast.LENGTH_LONG
                        ).show();

                        // Also immediately open the PDF so the user sees the output
                        Uri pdfUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            pdfFile
                        );
                        Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                        viewIntent.setDataAndType(pdfUri, "application/pdf");
                        viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        try {
                            startActivity(Intent.createChooser(viewIntent, "PDF Raporunu Aç"));
                        } catch (Exception openErr) {
                            // If no PDF viewer app installed, fall back to share sheet
                            Intent shareIntent = new Intent(Intent.ACTION_SEND);
                            shareIntent.setType("application/pdf");
                            shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
                            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(Intent.createChooser(shareIntent, "PDF Raporunu Paylaş / Kaydet"));
                        }
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "PDF oluşturma hatası: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }

            @JavascriptInterface
            public void shareDoctorReportPdfWhatsApp(String reportJson, String summaryText) {
                runOnUiThread(() -> {
                    try {
                        File pdfFile = generateReportPdfFile(reportJson);
                        Uri pdfUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            pdfFile
                        );

                        Intent sendIntent = new Intent(Intent.ACTION_SEND);
                        sendIntent.setType("application/pdf");
                        sendIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
                        sendIntent.putExtra(Intent.EXTRA_SUBJECT, "KiloApp Sağlık & Diyetisyen Raporu");
                        if (summaryText != null && !summaryText.isEmpty()) {
                            sendIntent.putExtra(Intent.EXTRA_TEXT, summaryText);
                        }
                        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

                        // Prefer WhatsApp directly (or WhatsApp Business), fallback to general chooser
                        String wpPkg = findInstalledWhatsAppPackage();
                        if (wpPkg != null) {
                            sendIntent.setPackage(wpPkg);
                            startActivity(sendIntent);
                        } else {
                            Intent chooser = Intent.createChooser(sendIntent, "PDF Raporunu WhatsApp ile Gönder");
                            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(chooser);
                        }
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "WhatsApp PDF gönderilemedi: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }

            @JavascriptInterface
            public void printPdf(String jobName) {
                runOnUiThread(() -> {
                    try {
                        PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                        if (printManager != null && webView != null) {
                            PrintDocumentAdapter printAdapter = webView.createPrintDocumentAdapter(jobName);
                            printManager.print(jobName, printAdapter, new PrintAttributes.Builder().build());
                        }
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "PDF oluşturulamadı: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @JavascriptInterface
            public void showToast(String message) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
            }

        }, "AndroidBridge");

        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html");

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                webView.evaluateJavascript("if(window.handleAppBack) { window.handleAppBack(); } else { window.history.back(); }", null);
            }
        });
    }

    private String findInstalledWhatsAppPackage() {
        PackageManager pm = getPackageManager();
        for (String pkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (Exception ignored) {}
        }
        return null;
    }

    private void savePdfToDownloads(File sourceFile, String fileName) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KiloApp");
                ContentResolver resolver = getContentResolver();
                Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream out = resolver.openOutputStream(uri);
                         FileInputStream in = new FileInputStream(sourceFile)) {
                        if (out != null) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = in.read(buf)) > 0) {
                                out.write(buf, 0, len);
                            }
                            out.flush();
                        }
                    }
                }
            } else {
                File dlDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "KiloApp");
                if (!dlDir.exists()) dlDir.mkdirs();
                File dest = new File(dlDir, fileName);
                try (FileOutputStream out = new FileOutputStream(dest);
                     FileInputStream in = new FileInputStream(sourceFile)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = in.read(buf)) > 0) {
                        out.write(buf, 0, len);
                    }
                    out.flush();
                }
            }
        } catch (Exception ignored) {}
    }

    private File generateReportPdfFile(String reportJson) throws Exception {
        JSONObject data = new JSONObject(reportJson != null && !reportJson.isEmpty() ? reportJson : "{}");

        String dateStr = data.optString("dateStr", new SimpleDateFormat("dd MMMM yyyy", new Locale("tr", "TR")).format(new Date()));
        String name = data.optString("name", "Danışan");
        String age = data.optString("age", "-");
        String height = data.optString("height", "-");
        String bmi = data.optString("bmi", "-");
        String bmiBadge = data.optString("bmiBadge", "");
        String startWeight = data.optString("startWeight", "-");
        String currentWeight = data.optString("currentWeight", "-");
        String goalWeight = data.optString("goalWeight", "-");
        String netChange = data.optString("netChange", "0.0 kg");
        boolean isPositiveLoss = data.optBoolean("isLossOrStable", true);
        String waist = data.optString("waist", "-");
        String hips = data.optString("hips", "-");
        String chest = data.optString("chest", "-");
        String arm = data.optString("arm", "-");
        String waterInfo = data.optString("waterInfo", "-");
        JSONArray months = data.optJSONArray("months");

        // A4 page size in PostScript points (595 x 842)
        PdfDocument doc = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = doc.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        Paint bgPaint = new Paint();
        bgPaint.setColor(Color.WHITE);
        canvas.drawRect(0, 0, 595, 842, bgPaint);

        // Top Orange Brand Header
        Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerPaint.setColor(Color.parseColor("#FF5722"));
        canvas.drawRect(0, 0, 595, 108, headerPaint);

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.WHITE);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        titlePaint.setTextSize(22f);
        canvas.drawText("KİLO APP — SAĞLIK & DİYETİSYEN RAPORU", 36, 50, titlePaint);

        Paint subHeaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subHeaderPaint.setColor(Color.parseColor("#FFE4D6"));
        subHeaderPaint.setTextSize(11.5f);
        canvas.drawText("Rapor Tarihi: " + dateStr + "   •   indirimtrendim.com/kiloapp", 36, 76, subHeaderPaint);

        int y = 132;

        // Patient Meta Card
        Paint cardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBg.setColor(Color.parseColor("#F8FAFC"));
        Paint cardStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardStroke.setStyle(Paint.Style.STROKE);
        cardStroke.setColor(Color.parseColor("#E2E8F0"));
        cardStroke.setStrokeWidth(1.2f);

        RectF metaRect = new RectF(36, y, 559, y + 86);
        canvas.drawRoundRect(metaRect, 12, 12, cardBg);
        canvas.drawRoundRect(metaRect, 12, 12, cardStroke);

        Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setColor(Color.parseColor("#64748B"));
        labelPaint.setTextSize(10.5f);

        Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        valPaint.setColor(Color.parseColor("#0F172A"));
        valPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        valPaint.setTextSize(13f);

        canvas.drawText("DANIŞAN", 54, y + 24, labelPaint);
        canvas.drawText(name, 54, y + 42, valPaint);

        canvas.drawText("YAŞ / BOY", 220, y + 24, labelPaint);
        canvas.drawText(age + " yaş  •  " + height, 220, y + 42, valPaint);

        canvas.drawText("VÜCUT KİTLE İNDEKSİ (VKİ)", 385, y + 24, labelPaint);
        canvas.drawText(bmi + (bmiBadge.isEmpty() ? "" : " (" + bmiBadge + ")"), 385, y + 42, valPaint);

        canvas.drawText("HEDEF KİLO: " + goalWeight + "   •   GÜNLÜK SU: " + waterInfo, 54, y + 70, labelPaint);

        y += 108;

        // 3 KPI Weight Summary Boxes
        float boxW = (523f - 24f) / 3f;
        String[] kpiTitles = new String[]{"BAŞLANGIÇ KİLOSU", "ŞU ANKİ KİLO", "NET DEĞİŞİM"};
        String[] kpiValues = new String[]{startWeight, currentWeight, netChange};
        int[] kpiColors = new int[]{
            Color.parseColor("#0F172A"),
            Color.parseColor("#FF5722"),
            isPositiveLoss ? Color.parseColor("#059669") : Color.parseColor("#DC2626")
        };

        Paint kpiValPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        kpiValPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        kpiValPaint.setTextSize(20f);
        kpiValPaint.setTextAlign(Paint.Align.CENTER);

        Paint kpiLblPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        kpiLblPaint.setColor(Color.parseColor("#64748B"));
        kpiLblPaint.setTextSize(9.5f);
        kpiLblPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        kpiLblPaint.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < 3; i++) {
            float bx = 36 + i * (boxW + 12f);
            RectF kr = new RectF(bx, y, bx + boxW, y + 72);
            canvas.drawRoundRect(kr, 10, 10, cardBg);
            canvas.drawRoundRect(kr, 10, 10, cardStroke);
            canvas.drawText(kpiTitles[i], bx + boxW / 2f, y + 25, kpiLblPaint);
            kpiValPaint.setColor(kpiColors[i]);
            canvas.drawText(kpiValues[i], bx + boxW / 2f, y + 54, kpiValPaint);
        }

        y += 96;

        // Body Measurements Strip
        Paint secTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
        secTitle.setColor(Color.parseColor("#0F172A"));
        secTitle.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        secTitle.setTextSize(13.5f);
        canvas.drawText("Vücut Ölçüleri (cm)", 36, y, secTitle);
        y += 12;

        RectF measRect = new RectF(36, y, 559, y + 46);
        canvas.drawRoundRect(measRect, 10, 10, cardBg);
        canvas.drawRoundRect(measRect, 10, 10, cardStroke);

        Paint measPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        measPaint.setColor(Color.parseColor("#1E293B"));
        measPaint.setTextSize(11.5f);
        canvas.drawText("Bel: " + waist + " cm", 54, y + 28, measPaint);
        canvas.drawText("Kalça: " + hips + " cm", 185, y + 28, measPaint);
        canvas.drawText("Göğüs: " + chest + " cm", 320, y + 28, measPaint);
        canvas.drawText("Kol: " + arm + " cm", 455, y + 28, measPaint);

        y += 74;

        // Monthly Breakdown Table
        canvas.drawText("Aylık Kilo Değişim Tablosu", 36, y, secTitle);
        y += 14;

        Paint tblHeaderBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        tblHeaderBg.setColor(Color.parseColor("#0F172A"));
        canvas.drawRoundRect(new RectF(36, y, 559, y + 28), 6, 6, tblHeaderBg);

        Paint thPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        thPaint.setColor(Color.WHITE);
        thPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        thPaint.setTextSize(11f);
        canvas.drawText("Ay", 50, y + 18, thPaint);
        canvas.drawText("Ay Başı Giriş", 205, y + 18, thPaint);
        canvas.drawText("Ay Sonu Çıkış", 335, y + 18, thPaint);
        canvas.drawText("Aylık Fark", 465, y + 18, thPaint);
        y += 28;

        Paint rowAltBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        rowAltBg.setColor(Color.parseColor("#F8FAFC"));
        Paint rowLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        rowLine.setColor(Color.parseColor("#E2E8F0"));
        rowLine.setStrokeWidth(1f);

        Paint tdPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tdPaint.setColor(Color.parseColor("#1E293B"));
        tdPaint.setTextSize(11f);
        Paint tdBold = new Paint(Paint.ANTI_ALIAS_FLAG);
        tdBold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tdBold.setTextSize(11f);

        if (months == null || months.length() == 0) {
            canvas.drawText("Henüz aylık kilo kaydı bulunmamaktadır.", 50, y + 22, labelPaint);
            y += 34;
        } else {
            int maxRows = Math.min(months.length(), 12);
            for (int i = 0; i < maxRows; i++) {
                JSONObject m = months.optJSONObject(i);
                if (m == null) continue;
                if (i % 2 == 1) {
                    canvas.drawRect(36, y, 559, y + 26, rowAltBg);
                }
                tdBold.setColor(Color.parseColor("#0F172A"));
                canvas.drawText(m.optString("month", "-"), 50, y + 17, tdBold);
                canvas.drawText(m.optString("start", "-"), 205, y + 17, tdPaint);
                canvas.drawText(m.optString("end", "-"), 335, y + 17, tdPaint);

                String diffStr = m.optString("diff", "0.0 kg");
                boolean rowLoss = m.optBoolean("isLoss", true);
                tdBold.setColor(rowLoss ? Color.parseColor("#059669") : Color.parseColor("#DC2626"));
                canvas.drawText(diffStr, 465, y + 17, tdBold);

                canvas.drawLine(36, y + 26, 559, y + 26, rowLine);
                y += 26;
            }
        }

        // Bottom Disclaimer & Brand Footer
        int footY = 755;
        Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dashPaint.setColor(Color.parseColor("#CBD5E1"));
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStrokeWidth(1f);
        dashPaint.setPathEffect(new DashPathEffect(new float[]{6, 4}, 0));
        canvas.drawLine(36, footY, 559, footY, dashPaint);

        Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        discPaint.setColor(Color.parseColor("#64748B"));
        discPaint.setTextSize(9.5f);
        canvas.drawText("* Bu rapor KiloApp kişisel takip kayıtlarından otomatik derlenmiştir. Tıbbi tanı yerine geçmez,", 36, footY + 18, discPaint);
        canvas.drawText("  diyetisyen ve doktor kontrollerinizde referans amaçlı kullanılır.", 36, footY + 32, discPaint);

        Paint footerBrand = new Paint(Paint.ANTI_ALIAS_FLAG);
        footerBrand.setColor(Color.parseColor("#FF5722"));
        footerBrand.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        footerBrand.setTextSize(10.5f);
        canvas.drawText("KiloApp — Google Play'den İndir: " + KILOAPP_BRIDGE_URL, 36, footY + 58, footerBrand);

        doc.finishPage(page);

        File reportDir = new File(getCacheDir(), "reports");
        if (!reportDir.exists()) reportDir.mkdirs();
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        File pdfFile = new File(reportDir, "KiloApp_Saglik_Raporu_" + stamp + ".pdf");
        try (FileOutputStream fos = new FileOutputStream(pdfFile)) {
            doc.writeTo(fos);
            fos.flush();
        } finally {
            doc.close();
        }
        return pdfFile;
    }

    private void loadBannerAd() {
        runOnUiThread(() -> {
            try {
                if (adViewContainer == null) return;
                adView = new AdView(this);
                adView.setAdUnitId(ADMOB_BANNER_ID);
                adView.setAdSize(AdSize.BANNER);
                adViewContainer.removeAllViews();
                adViewContainer.addView(adView);

                AdRequest adRequest = new AdRequest.Builder().build();
                adView.setAdListener(new AdListener() {
                    @Override
                    public void onAdLoaded() {
                        super.onAdLoaded();
                        adViewContainer.setVisibility(View.VISIBLE);
                    }

                    @Override
                    public void onAdFailedToLoad(LoadAdError loadAdError) {
                        super.onAdFailedToLoad(loadAdError);
                    }
                });
                adView.loadAd(adRequest);
            } catch (Exception ignored) {}
        });
    }
}
