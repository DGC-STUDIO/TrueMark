package com.truemark.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_PICK_IMAGE = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private CertificateStore certStore;

    // UI refs
    private ImageView imgPreview;
    private LinearLayout emptyPreviewHint;
    private ProgressBar scanProgress;
    private Button btnSelectImage;
    private TextView btnHistory;

    private LinearLayout cardVerdict;
    private ImageView imgVerdictIcon;
    private TextView txtVerdictTitle;
    private TextView txtVerdictSubtitle;
    private ProgressBar scoreBar;
    private TextView txtSignals;

    private LinearLayout cardCertify;
    private TextView txtBlockNotice;
    private Button btnTopLeft;
    private Button btnTopRight;
    private EditText edtOwnerName;
    private Button btnMarkAndCertify;

    private LinearLayout cardSaved;
    private TextView txtSavedDetails;
    private Button btnViewCertAgain;

    // Current scan state
    private Bitmap currentBitmap;
    private String currentFileName = "";
    private String currentSha256 = "";
    private AiDetector.AnalysisResult currentResult;
    private String selectedCorner = CertificateData.CORNER_TOP_LEFT;
    private CertificateData lastSavedCert;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        certStore = new CertificateStore(this);
        bindViews();
        wireActions();

        String lastOwner = certStore.getLastOwnerName();
        if (!lastOwner.isEmpty()) {
            edtOwnerName.setText(lastOwner);
        }
    }

    private void bindViews() {
        imgPreview = findViewById(R.id.imgPreview);
        emptyPreviewHint = findViewById(R.id.emptyPreviewHint);
        scanProgress = findViewById(R.id.scanProgress);
        btnSelectImage = findViewById(R.id.btnSelectImage);
        btnHistory = findViewById(R.id.btnHistory);

        cardVerdict = findViewById(R.id.cardVerdict);
        imgVerdictIcon = findViewById(R.id.imgVerdictIcon);
        txtVerdictTitle = findViewById(R.id.txtVerdictTitle);
        txtVerdictSubtitle = findViewById(R.id.txtVerdictSubtitle);
        scoreBar = findViewById(R.id.scoreBar);
        txtSignals = findViewById(R.id.txtSignals);

        cardCertify = findViewById(R.id.cardCertify);
        txtBlockNotice = findViewById(R.id.txtBlockNotice);
        btnTopLeft = findViewById(R.id.btnTopLeft);
        btnTopRight = findViewById(R.id.btnTopRight);
        edtOwnerName = findViewById(R.id.edtOwnerName);
        btnMarkAndCertify = findViewById(R.id.btnMarkAndCertify);

        cardSaved = findViewById(R.id.cardSaved);
        txtSavedDetails = findViewById(R.id.txtSavedDetails);
        btnViewCertAgain = findViewById(R.id.btnViewCertAgain);
    }

    private void wireActions() {
        btnSelectImage.setOnClickListener(v -> openImagePicker());
        btnHistory.setOnClickListener(v -> showHistoryDialog());

        btnTopLeft.setOnClickListener(v -> {
            selectedCorner = CertificateData.CORNER_TOP_LEFT;
            updateCornerButtons();
        });
        btnTopRight.setOnClickListener(v -> {
            selectedCorner = CertificateData.CORNER_TOP_RIGHT;
            updateCornerButtons();
        });

        btnMarkAndCertify.setOnClickListener(v -> markAndCreateCertificate());
        btnViewCertAgain.setOnClickListener(v -> {
            if (lastSavedCert != null) {
                showOwnerCertificateDialog(lastSavedCert, "Owner Certificate Created");
            }
        });
    }

    private void updateCornerButtons() {
        boolean isLeft = CertificateData.CORNER_TOP_LEFT.equals(selectedCorner);
        btnTopLeft.setBackgroundResource(isLeft ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnTopLeft.setTextColor(getColor(isLeft ? R.color.text_primary : R.color.text_secondary));
        btnTopRight.setBackgroundResource(!isLeft ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnTopRight.setTextColor(getColor(!isLeft ? R.color.text_primary : R.color.text_secondary));
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQ_PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            processSelectedImage(data.getData());
        }
    }

    private void processSelectedImage(Uri uri) {
        scanProgress.setVisibility(View.VISIBLE);
        emptyPreviewHint.setVisibility(View.GONE);
        cardVerdict.setVisibility(View.GONE);
        cardCertify.setVisibility(View.GONE);
        cardSaved.setVisibility(View.GONE);
        btnSelectImage.setEnabled(false);

        executor.execute(() -> {
            try {
                byte[] rawBytes = readAllBytes(uri);
                String fileName = queryFileName(uri);
                String sha256 = CertificateStore.sha256Hex(rawBytes);

                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.length, opts);
                if (bitmap == null) {
                    throw new IllegalStateException("Could not decode image file.");
                }

                // Step 1: Check if this image ALREADY has an Owner Certificate!
                // Priority: (1) Invisible pixel LSB watermark -> (2) PNG tEXt chunk -> (3) Local hash registry
                CertificateData existingCert = null;

                String stegoJson = StegoCodec.extract(bitmap);
                if (stegoJson != null) {
                    existingCert = CertificateData.fromJson(stegoJson);
                    if (existingCert != null) {
                        existingCert.detectedVia = "Invisible Pixel Watermark (LSB)";
                    }
                }

                if (existingCert == null && PngChunkCodec.isPng(rawBytes)) {
                    String pngJson = PngChunkCodec.extractCertificate(rawBytes);
                    if (pngJson != null) {
                        existingCert = CertificateData.fromJson(pngJson);
                        if (existingCert != null) {
                            existingCert.detectedVia = "Embedded PNG Certificate Metadata";
                        }
                    }
                }

                if (existingCert == null) {
                    existingCert = certStore.findByHash(sha256);
                    if (existingCert != null) {
                        existingCert.detectedVia = "Local Device Certificate Registry";
                    }
                }

                // Step 2: Run offline AI-generated image check
                AiDetector.AnalysisResult analysis = AiDetector.analyze(rawBytes, bitmap, fileName);

                final CertificateData foundCert = existingCert;
                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnSelectImage.setEnabled(true);

                    currentBitmap = bitmap;
                    currentFileName = fileName;
                    currentSha256 = sha256;
                    currentResult = analysis;

                    imgPreview.setImageBitmap(bitmap);
                    imgPreview.setVisibility(View.VISIBLE);

                    if (foundCert != null) {
                        // Already scanned & certified! Pop up Owner Certificate immediately.
                        lastSavedCert = foundCert;
                        showAlreadyCertifiedState(foundCert);
                        showOwnerCertificateDialog(foundCert, "Already Verified & Certified");
                    } else {
                        showAnalysisState(analysis);
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnSelectImage.setEnabled(true);
                    emptyPreviewHint.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "Error reading image: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showAlreadyCertifiedState(CertificateData cert) {
        cardVerdict.setVisibility(View.VISIBLE);
        cardVerdict.setBackgroundResource(R.drawable.bg_card_verified);
        imgVerdictIcon.setImageResource(R.drawable.ic_truemark_shield);
        txtVerdictTitle.setText("Certified Image — Owner Found!");
        txtVerdictTitle.setTextColor(getColor(R.color.emerald_text));
        txtVerdictSubtitle.setText("Owned by " + cert.ownerName + "  •  ID: " + cert.certificateId);
        scoreBar.setProgress(Math.max(0, Math.min(100, cert.aiScore)));
        scoreBar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.emerald_primary)));
        txtSignals.setText(
                "• Owner: " + cert.ownerName + "\n"
                        + "• Issued: " + cert.formattedDate + "\n"
                        + "• Corner Mark: " + cert.getCornerLabel() + "\n"
                        + "• Verified Via: " + (cert.detectedVia != null ? cert.detectedVia : "Embedded Certificate")
        );

        // Hide fresh certification form (already certified)
        cardCertify.setVisibility(View.GONE);
        cardSaved.setVisibility(View.VISIBLE);
        txtSavedDetails.setText("Registered Owner: " + cert.ownerName
                + "\nCertificate ID: " + cert.certificateId
                + "\nFile: " + cert.savedFileName);
    }

    private void showAnalysisState(AiDetector.AnalysisResult result) {
        cardVerdict.setVisibility(View.VISIBLE);
        cardCertify.setVisibility(View.VISIBLE);
        cardSaved.setVisibility(View.GONE);

        StringBuilder signalsText = new StringBuilder();
        for (String r : result.reasons) {
            signalsText.append("• ").append(r).append("\n");
        }
        txtSignals.setText(signalsText.toString().trim());
        scoreBar.setProgress(result.aiScore);

        if (result.isAiGenerated) {
            cardVerdict.setBackgroundResource(R.drawable.bg_card_danger);
            imgVerdictIcon.setImageResource(R.drawable.ic_shield_blocked);
            txtVerdictTitle.setText(result.verdict);
            txtVerdictTitle.setTextColor(getColor(R.color.danger_text));
            txtVerdictSubtitle.setText("AI Score: " + result.aiScore + "/100  •  " + result.confidenceLabel);
            scoreBar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.danger_primary)));

            // LOCK marking controls when AI-generated!
            txtBlockNotice.setVisibility(View.VISIBLE);
            btnTopLeft.setEnabled(false);
            btnTopRight.setEnabled(false);
            edtOwnerName.setEnabled(false);
            btnMarkAndCertify.setEnabled(false);
            btnMarkAndCertify.setBackgroundResource(R.drawable.btn_disabled);
            btnMarkAndCertify.setTextColor(getColor(R.color.text_muted));
            btnMarkAndCertify.setText("Blocked — Cannot Mark AI Image");
        } else {
            cardVerdict.setBackgroundResource(R.drawable.bg_card_verified);
            imgVerdictIcon.setImageResource(R.drawable.ic_truemark_shield);
            txtVerdictTitle.setText(result.verdict);
            txtVerdictTitle.setTextColor(getColor(R.color.emerald_text));
            txtVerdictSubtitle.setText("AI Score: " + result.aiScore + "/100  •  " + result.confidenceLabel);
            scoreBar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.emerald_primary)));

            // ENABLE marking controls for non-AI images!
            txtBlockNotice.setVisibility(View.GONE);
            btnTopLeft.setEnabled(true);
            btnTopRight.setEnabled(true);
            edtOwnerName.setEnabled(true);
            btnMarkAndCertify.setEnabled(true);
            btnMarkAndCertify.setBackgroundResource(R.drawable.btn_primary);
            btnMarkAndCertify.setTextColor(getColor(R.color.bg_dark));
            btnMarkAndCertify.setText(R.string.mark_and_certify);
            updateCornerButtons();
        }
    }

    private void markAndCreateCertificate() {
        if (currentBitmap == null || currentResult == null) return;
        if (currentResult.isAiGenerated) {
            Toast.makeText(this, "AI-generated images cannot be marked.", Toast.LENGTH_SHORT).show();
            return;
        }

        String ownerName = edtOwnerName.getText().toString().trim();
        if (ownerName.isEmpty()) {
            edtOwnerName.setError("Please enter the owner name");
            edtOwnerName.requestFocus();
            return;
        }

        btnMarkAndCertify.setEnabled(false);
        scanProgress.setVisibility(View.VISIBLE);

        final Bitmap src = currentBitmap;
        final String corner = selectedCorner;
        final int aiScore = currentResult.aiScore;
        final String origSha = currentSha256;
        final String origFile = currentFileName;

        executor.execute(() -> {
            try {
                // 1) Create Owner Certificate
                CertificateData cert = CertificateData.createNew(ownerName, corner, aiScore, origSha, origFile);
                String certJson = cert.toJson();

                // 2) Scale down only if absurdly huge (> 4096px) to keep PNG save fast
                Bitmap work = src;
                int maxSide = Math.max(src.getWidth(), src.getHeight());
                if (maxSide > 4096) {
                    float scale = 4096f / maxSide;
                    work = Bitmap.createScaledBitmap(src,
                            Math.round(src.getWidth() * scale),
                            Math.round(src.getHeight() * scale),
                            true);
                }

                // 3) Stamp visible verification logo badge on Top-Left or Top-Right corner
                Bitmap stamped = LogoStamper.stampCornerBadge(work, corner, ownerName);

                // 4) Embed invisible CRC-protected Owner Certificate into bottom-row pixel LSBs
                Bitmap watermarked = StegoCodec.embed(stamped, certJson);
                Bitmap finalBitmap = watermarked != null ? watermarked : stamped;

                // 5) Compress as lossless PNG (preserves pixel watermark)
                ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut);
                byte[] rawPng = pngOut.toByteArray();

                // 6) Also embed Owner Certificate inside PNG tEXt chunk ("TrueMarkCert")
                byte[] finalPng = PngChunkCodec.embedCertificate(rawPng, certJson);

                // 7) Save to Gallery under Pictures/TrueMark/ with Owner Name in filename
                ImageSaver.SaveResult saveResult = ImageSaver.saveCertifiedPng(this, finalPng, cert.savedFileName);
                String outputSha = CertificateStore.sha256Hex(finalPng);

                // 8) Save in local offline registry
                cert.detectedVia = "Invisible Pixel Watermark + PNG Metadata";
                certStore.saveCertificate(cert, outputSha);

                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnMarkAndCertify.setEnabled(true);
                    lastSavedCert = cert;

                    imgPreview.setImageBitmap(finalBitmap);
                    cardCertify.setVisibility(View.GONE);
                    cardSaved.setVisibility(View.VISIBLE);
                    txtSavedDetails.setText(
                            "Owner: " + cert.ownerName + "\n"
                                    + "Certificate ID: " + cert.certificateId + "\n"
                                    + "Corner Mark: " + cert.getCornerLabel() + "\n"
                                    + "Saved to: " + saveResult.displayPath
                    );

                    showOwnerCertificateDialog(cert, "Owner Certificate Created!");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnMarkAndCertify.setEnabled(true);
                    Toast.makeText(this, "Failed to save certified image: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showOwnerCertificateDialog(CertificateData cert, String titleText) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_owner_certificate);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        TextView dlgTitle = dialog.findViewById(R.id.dlgTitle);
        TextView dlgOwnerName = dialog.findViewById(R.id.dlgOwnerName);
        TextView dlgDetails = dialog.findViewById(R.id.dlgDetails);
        Button btnClose = dialog.findViewById(R.id.btnDlgClose);

        dlgTitle.setText(titleText);
        dlgOwnerName.setText(cert.ownerName);

        String shortHash = (cert.imageSha256 != null && cert.imageSha256.length() >= 14)
                ? cert.imageSha256.substring(0, 14) + "…"
                : "N/A";

        String details = "Certificate ID:  " + cert.certificateId + "\n"
                + "Issued On:  " + cert.formattedDate + "\n"
                + "Badge Position:  " + cert.getCornerLabel() + "\n"
                + "AI Risk Score:  " + cert.aiScore + "/100 (Passed)\n"
                + "File Name:  " + cert.savedFileName + "\n"
                + "Fingerprint:  " + shortHash + "\n"
                + "Verified Via:  " + (cert.detectedVia != null ? cert.detectedVia : "Embedded Certificate");
        dlgDetails.setText(details);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void showHistoryDialog() {
        List<CertificateData> certs = certStore.getAllCertificates();
        if (certs.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Issued Certificates")
                    .setMessage("No certified images yet.\n\nScan a non-AI image, choose a corner badge, and enter an owner name to issue your first Owner Certificate.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        String[] items = new String[certs.size()];
        for (int i = 0; i < certs.size(); i++) {
            CertificateData c = certs.get(i);
            items[i] = c.ownerName + "  (" + c.certificateId + ")\n" + c.formattedDate + " • " + c.getCornerLabel();
        }

        new AlertDialog.Builder(this)
                .setTitle("Issued Owner Certificates (" + certs.size() + ")")
                .setItems(items, (d, which) -> showOwnerCertificateDialog(certs.get(which), "Owner Certificate"))
                .setPositiveButton("Close", null)
                .show();
    }

    private byte[] readAllBytes(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new IllegalStateException("Cannot open selected image.");
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private String queryFileName(Uri uri) {
        String name = "image";
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String found = cursor.getString(idx);
                    if (found != null && !found.isEmpty()) name = found;
                }
            }
        } catch (Exception ignored) {
        }
        return name;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
