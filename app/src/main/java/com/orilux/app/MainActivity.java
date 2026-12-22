package com.orilux.app;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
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
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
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

    // UI references
    private FrameLayout previewContainer;
    private ImageView imgPreview;
    private ImageView imgEmptyPrism;
    private LinearLayout emptyPreviewHint;
    private LinearLayout liveBadgeOverlay;
    private ImageView liveBadgeLogo;
    private LinearLayout liveBadgeTextWrap;
    private TextView liveBadgeTitle;
    private TextView liveBadgeSub;
    private View scanBeam;
    private ProgressBar scanProgress;

    private Button btnSelectImage;
    private TextView btnVault;

    private LinearLayout cardVerdict;
    private AuthenticityGaugeView authGauge;
    private TextView txtVerdictBadge;
    private TextView txtVerdictTitle;
    private TextView txtVerdictSubtitle;
    private TextView btnToggleSignals;
    private LinearLayout signalsContainer;
    private TextView txtSignals;

    private LinearLayout cardCertify;
    private TextView txtStudioSubtitle;
    private TextView txtBlockNotice;
    private Button btnTopLeft;
    private Button btnTopRight;
    private Button btnStyleGlass;
    private Button btnStyleEmblem;
    private Button btnStyleStamp;
    private TextView txtScaleValue;
    private SeekBar seekBadgeScale;
    private EditText edtOwnerName;
    private Button btnMarkAndCertify;

    private LinearLayout cardSaved;
    private TextView txtSavedDetails;
    private Button btnViewCertAgain;
    private Button btnShareSaved;

    // Animations
    private ObjectAnimator floatAnim;
    private ObjectAnimator scanAnim;

    // State
    private Bitmap currentBitmap;
    private String currentFileName = "";
    private String currentSha256 = "";
    private AiDetector.AnalysisResult currentResult;
    private String selectedCorner = CertificateData.CORNER_TOP_LEFT;
    private String selectedStyle = CertificateData.STYLE_GLASS;
    private int selectedScalePercent = 100;
    private CertificateData lastSavedCert;
    private Uri lastSavedUri;
    private boolean signalsExpanded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        certStore = new CertificateStore(this);
        selectedStyle = certStore.getLastBadgeStyle();
        selectedScalePercent = Math.max(70, Math.min(135, certStore.getLastBadgeScale()));

        bindViews();
        wireActions();

        String lastOwner = certStore.getLastOwnerName();
        if (!lastOwner.isEmpty()) {
            edtOwnerName.setText(lastOwner);
        }
        seekBadgeScale.setProgress(selectedScalePercent - 70);
        txtScaleValue.setText(selectedScalePercent + "%");

        updateCornerButtons();
        updateStyleButtons();
        updateVaultCount();
        startIdleFloatAnimation();
    }

    private void bindViews() {
        previewContainer = findViewById(R.id.previewContainer);
        imgPreview = findViewById(R.id.imgPreview);
        imgEmptyPrism = findViewById(R.id.imgEmptyPrism);
        emptyPreviewHint = findViewById(R.id.emptyPreviewHint);
        liveBadgeOverlay = findViewById(R.id.liveBadgeOverlay);
        liveBadgeLogo = findViewById(R.id.liveBadgeLogo);
        liveBadgeTextWrap = findViewById(R.id.liveBadgeTextWrap);
        liveBadgeTitle = findViewById(R.id.liveBadgeTitle);
        liveBadgeSub = findViewById(R.id.liveBadgeSub);
        scanBeam = findViewById(R.id.scanBeam);
        scanProgress = findViewById(R.id.scanProgress);

        btnSelectImage = findViewById(R.id.btnSelectImage);
        btnVault = findViewById(R.id.btnVault);

        cardVerdict = findViewById(R.id.cardVerdict);
        authGauge = findViewById(R.id.authGauge);
        txtVerdictBadge = findViewById(R.id.txtVerdictBadge);
        txtVerdictTitle = findViewById(R.id.txtVerdictTitle);
        txtVerdictSubtitle = findViewById(R.id.txtVerdictSubtitle);
        btnToggleSignals = findViewById(R.id.btnToggleSignals);
        signalsContainer = findViewById(R.id.signalsContainer);
        txtSignals = findViewById(R.id.txtSignals);

        cardCertify = findViewById(R.id.cardCertify);
        txtStudioSubtitle = findViewById(R.id.txtStudioSubtitle);
        txtBlockNotice = findViewById(R.id.txtBlockNotice);
        btnTopLeft = findViewById(R.id.btnTopLeft);
        btnTopRight = findViewById(R.id.btnTopRight);
        btnStyleGlass = findViewById(R.id.btnStyleGlass);
        btnStyleEmblem = findViewById(R.id.btnStyleEmblem);
        btnStyleStamp = findViewById(R.id.btnStyleStamp);
        txtScaleValue = findViewById(R.id.txtScaleValue);
        seekBadgeScale = findViewById(R.id.seekBadgeScale);
        edtOwnerName = findViewById(R.id.edtOwnerName);
        btnMarkAndCertify = findViewById(R.id.btnMarkAndCertify);

        cardSaved = findViewById(R.id.cardSaved);
        txtSavedDetails = findViewById(R.id.txtSavedDetails);
        btnViewCertAgain = findViewById(R.id.btnViewCertAgain);
        btnShareSaved = findViewById(R.id.btnShareSaved);
    }

    private void wireActions() {
        btnSelectImage.setOnClickListener(v -> {
            pulseTap(v);
            openImagePicker();
        });
        btnVault.setOnClickListener(v -> {
            pulseTap(v);
            showVaultDialog();
        });

        btnToggleSignals.setOnClickListener(v -> {
            signalsExpanded = !signalsExpanded;
            signalsContainer.setVisibility(signalsExpanded ? View.VISIBLE : View.GONE);
            btnToggleSignals.setText(signalsExpanded ? "Hide forensic notes ▴" : "View forensic notes ▾");
            if (signalsExpanded) {
                animateCardIn(signalsContainer);
            }
        });

        btnTopLeft.setOnClickListener(v -> {
            selectedCorner = CertificateData.CORNER_TOP_LEFT;
            updateCornerButtons();
            updateLiveBadgePreview(true);
            pulseTap(v);
        });
        btnTopRight.setOnClickListener(v -> {
            selectedCorner = CertificateData.CORNER_TOP_RIGHT;
            updateCornerButtons();
            updateLiveBadgePreview(true);
            pulseTap(v);
        });

        btnStyleGlass.setOnClickListener(v -> {
            selectedStyle = CertificateData.STYLE_GLASS;
            updateStyleButtons();
            updateLiveBadgePreview(true);
            certStore.saveBadgePrefs(selectedStyle, selectedScalePercent);
            pulseTap(v);
        });
        btnStyleEmblem.setOnClickListener(v -> {
            selectedStyle = CertificateData.STYLE_EMBLEM;
            updateStyleButtons();
            updateLiveBadgePreview(true);
            certStore.saveBadgePrefs(selectedStyle, selectedScalePercent);
            pulseTap(v);
        });
        btnStyleStamp.setOnClickListener(v -> {
            selectedStyle = CertificateData.STYLE_STAMP;
            updateStyleButtons();
            updateLiveBadgePreview(true);
            certStore.saveBadgePrefs(selectedStyle, selectedScalePercent);
            pulseTap(v);
        });

        seekBadgeScale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                selectedScalePercent = 70 + progress;
                txtScaleValue.setText(selectedScalePercent + "%");
                updateLiveBadgePreview(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                certStore.saveBadgePrefs(selectedStyle, selectedScalePercent);
            }
        });

        edtOwnerName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateLiveBadgePreview(false);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnMarkAndCertify.setOnClickListener(v -> {
            pulseTap(v);
            markAndCreateCertificate();
        });

        btnViewCertAgain.setOnClickListener(v -> {
            if (lastSavedCert != null) {
                showOwnerCertificateDialog(lastSavedCert, "Verified Orilux Original");
            }
        });

        btnShareSaved.setOnClickListener(v -> shareCurrentImage());
    }

    private void startIdleFloatAnimation() {
        if (floatAnim != null) floatAnim.cancel();
        floatAnim = ObjectAnimator.ofFloat(imgEmptyPrism, "translationY", -8f, 8f);
        floatAnim.setDuration(2400);
        floatAnim.setRepeatMode(ValueAnimator.REVERSE);
        floatAnim.setRepeatCount(ValueAnimator.INFINITE);
        floatAnim.setInterpolator(new DecelerateInterpolator());
        floatAnim.start();
    }

    private void startScanBeam() {
        scanBeam.setVisibility(View.VISIBLE);
        int h = Math.max(previewContainer.getHeight(), 260);
        if (scanAnim != null) scanAnim.cancel();
        scanAnim = ObjectAnimator.ofFloat(scanBeam, "translationY", -60f, h + 10f);
        scanAnim.setDuration(1100);
        scanAnim.setRepeatCount(ValueAnimator.INFINITE);
        scanAnim.setInterpolator(new LinearInterpolator());
        scanAnim.start();
    }

    private void stopScanBeam() {
        if (scanAnim != null) {
            scanAnim.cancel();
            scanAnim = null;
        }
        scanBeam.setVisibility(View.GONE);
    }

    private void pulseTap(View v) {
        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).withEndAction(() ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new OvershootInterpolator(2.2f)).start()
        ).start();
    }

    private void animateCardIn(View v) {
        v.setAlpha(0f);
        v.setTranslationY(24f);
        v.animate().alpha(1f).translationY(0f).setDuration(380)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    private void updateCornerButtons() {
        boolean isLeft = CertificateData.CORNER_TOP_LEFT.equals(selectedCorner);
        btnTopLeft.setBackgroundResource(isLeft ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnTopLeft.setTextColor(getColor(isLeft ? R.color.glacier_deep : R.color.ink_secondary));
        btnTopRight.setBackgroundResource(!isLeft ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnTopRight.setTextColor(getColor(!isLeft ? R.color.glacier_deep : R.color.ink_secondary));
    }

    private void updateStyleButtons() {
        boolean g = CertificateData.STYLE_GLASS.equals(selectedStyle);
        boolean e = CertificateData.STYLE_EMBLEM.equals(selectedStyle);
        boolean s = CertificateData.STYLE_STAMP.equals(selectedStyle);

        btnStyleGlass.setBackgroundResource(g ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnStyleGlass.setTextColor(getColor(g ? R.color.glacier_deep : R.color.ink_secondary));
        btnStyleEmblem.setBackgroundResource(e ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnStyleEmblem.setTextColor(getColor(e ? R.color.glacier_deep : R.color.ink_secondary));
        btnStyleStamp.setBackgroundResource(s ? R.drawable.btn_corner_selected : R.drawable.btn_corner_unselected);
        btnStyleStamp.setTextColor(getColor(s ? R.color.glacier_deep : R.color.ink_secondary));
    }

    private void updateLiveBadgePreview(boolean bounce) {
        if (currentResult == null || currentResult.isAiGenerated || cardCertify.getVisibility() != View.VISIBLE) {
            liveBadgeOverlay.setVisibility(View.GONE);
            return;
        }
        liveBadgeOverlay.setVisibility(View.VISIBLE);

        // Position in Top-Left or Top-Right
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) liveBadgeOverlay.getLayoutParams();
        boolean isRight = CertificateData.CORNER_TOP_RIGHT.equals(selectedCorner);
        lp.gravity = Gravity.TOP | (isRight ? Gravity.END : Gravity.START);
        liveBadgeOverlay.setLayoutParams(lp);

        String ownerText = edtOwnerName.getText().toString().trim();
        if (ownerText.length() > 14) ownerText = ownerText.substring(0, 13) + "…";

        float scaleF = selectedScalePercent / 100f;
        liveBadgeOverlay.setScaleX(scaleF);
        liveBadgeOverlay.setScaleY(scaleF);
        liveBadgeOverlay.setPivotX(isRight ? liveBadgeOverlay.getWidth() : 0f);
        liveBadgeOverlay.setPivotY(0f);

        if (CertificateData.STYLE_EMBLEM.equals(selectedStyle)) {
            liveBadgeOverlay.setBackgroundColor(Color.TRANSPARENT);
            liveBadgeOverlay.setPadding(4, 4, 4, 4);
            liveBadgeOverlay.setElevation(0f);
            liveBadgeTextWrap.setVisibility(View.GONE);
            liveBadgeLogo.getLayoutParams().width = dp(40);
            liveBadgeLogo.getLayoutParams().height = dp(40);
            liveBadgeLogo.requestLayout();
        } else if (CertificateData.STYLE_STAMP.equals(selectedStyle)) {
            liveBadgeOverlay.setBackgroundResource(R.drawable.bg_floating_stamp);
            liveBadgeOverlay.setPadding(dp(9), dp(6), dp(11), dp(6));
            liveBadgeOverlay.setElevation(dp(4));
            liveBadgeTextWrap.setVisibility(View.VISIBLE);
            liveBadgeLogo.getLayoutParams().width = dp(24);
            liveBadgeLogo.getLayoutParams().height = dp(24);
            liveBadgeLogo.requestLayout();
            liveBadgeTitle.setText("ORILUX ORIGINAL");
            liveBadgeTitle.setTextSize(8.5f);
            liveBadgeSub.setText(ownerText.isEmpty() ? "Verified Artist" : ownerText);
            liveBadgeSub.setTextSize(10.5f);
            liveBadgeSub.setTextColor(getColor(R.color.ink_primary));
        } else {
            liveBadgeOverlay.setBackgroundResource(R.drawable.bg_floating_pill);
            liveBadgeOverlay.setPadding(dp(10), dp(6), dp(12), dp(6));
            liveBadgeOverlay.setElevation(dp(5));
            liveBadgeTextWrap.setVisibility(View.VISIBLE);
            liveBadgeLogo.getLayoutParams().width = dp(24);
            liveBadgeLogo.getLayoutParams().height = dp(24);
            liveBadgeLogo.requestLayout();
            liveBadgeTitle.setText("Orilux");
            liveBadgeTitle.setTextSize(11f);
            liveBadgeSub.setText(ownerText.isEmpty() ? "VERIFIED" : ownerText.toUpperCase());
            liveBadgeSub.setTextSize(7.5f);
            liveBadgeSub.setTextColor(getColor(R.color.glacier_primary));
        }

        if (bounce) {
            liveBadgeOverlay.setScaleX(scaleF * 0.78f);
            liveBadgeOverlay.setScaleY(scaleF * 0.78f);
            liveBadgeOverlay.animate()
                    .scaleX(scaleF).scaleY(scaleF)
                    .setDuration(260)
                    .setInterpolator(new OvershootInterpolator(2.4f))
                    .start();
        }
    }

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private void updateVaultCount() {
        int count = certStore.getAllCertificates().size();
        btnVault.setText("Vault (" + count + ")");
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
        if (floatAnim != null) floatAnim.cancel();
        emptyPreviewHint.setVisibility(View.GONE);
        liveBadgeOverlay.setVisibility(View.GONE);
        cardVerdict.setVisibility(View.GONE);
        cardCertify.setVisibility(View.GONE);
        cardSaved.setVisibility(View.GONE);
        signalsExpanded = false;
        signalsContainer.setVisibility(View.GONE);
        btnToggleSignals.setText("View forensic notes ▾");

        scanProgress.setVisibility(View.VISIBLE);
        startScanBeam();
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

                // Step 1: Check if ALREADY certified by Orilux (or legacy TrueMark)
                CertificateData existingCert = null;

                String stegoJson = StegoCodec.extract(bitmap);
                if (stegoJson != null) {
                    existingCert = CertificateData.fromJson(stegoJson);
                    if (existingCert != null) {
                        existingCert.detectedVia = "Invisible Pixel Seal (LSB)";
                    }
                }

                if (existingCert == null && PngChunkCodec.isPng(rawBytes)) {
                    String pngJson = PngChunkCodec.extractCertificate(rawBytes);
                    if (pngJson != null) {
                        existingCert = CertificateData.fromJson(pngJson);
                        if (existingCert != null) {
                            existingCert.detectedVia = "Embedded PNG Provenance Chunk";
                        }
                    }
                }

                if (existingCert == null) {
                    existingCert = certStore.findByHash(sha256);
                    if (existingCert != null) {
                        existingCert.detectedVia = "On-Device Certificate Vault";
                    }
                }

                // Step 2: Run offline AI synthesis check
                AiDetector.AnalysisResult analysis = AiDetector.analyze(rawBytes, bitmap, fileName);

                // Brief visual pause so the shimmer scan beam feels intentional & smooth
                try { Thread.sleep(550); } catch (InterruptedException ignored) {}

                final CertificateData foundCert = existingCert;
                mainHandler.post(() -> {
                    stopScanBeam();
                    scanProgress.setVisibility(View.GONE);
                    btnSelectImage.setEnabled(true);
                    btnSelectImage.setText(R.string.change_image);

                    currentBitmap = bitmap;
                    currentFileName = fileName;
                    currentSha256 = sha256;
                    currentResult = analysis;
                    lastSavedUri = uri;

                    imgPreview.setImageBitmap(bitmap);
                    imgPreview.setVisibility(View.VISIBLE);
                    imgPreview.setAlpha(0f);
                    imgPreview.animate().alpha(1f).setDuration(300).start();

                    if (foundCert != null) {
                        lastSavedCert = foundCert;
                        showAlreadyCertifiedState(foundCert);
                        showOwnerCertificateDialog(foundCert, "Already Verified & Certified");
                    } else {
                        showAnalysisState(analysis);
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    stopScanBeam();
                    scanProgress.setVisibility(View.GONE);
                    btnSelectImage.setEnabled(true);
                    emptyPreviewHint.setVisibility(View.VISIBLE);
                    startIdleFloatAnimation();
                    Toast.makeText(this, "Could not read image: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showAlreadyCertifiedState(CertificateData cert) {
        liveBadgeOverlay.setVisibility(View.GONE);
        cardVerdict.setVisibility(View.VISIBLE);
        cardVerdict.setBackgroundResource(R.drawable.bg_card_verified);
        txtVerdictBadge.setText("ORILUX CERTIFIED PROVENANCE");
        txtVerdictBadge.setTextColor(getColor(R.color.teal_ink));
        txtVerdictTitle.setText("Owner Seal Found");
        txtVerdictSubtitle.setText("Registered to " + cert.ownerName + " · " + cert.certificateId);
        authGauge.setScoreAnimated(cert.getAuthenticityScore(), false);

        txtSignals.setText(
                "✦ Owner: " + cert.ownerName + "\n"
                        + "✦ Issued: " + cert.formattedDate + "\n"
                        + "✦ Badge: " + cert.getStyleLabel() + " (" + cert.getCornerLabel() + ")\n"
                        + "✦ Verified Via: " + (cert.detectedVia != null ? cert.detectedVia : "Embedded Seal")
        );

        cardCertify.setVisibility(View.GONE);
        cardSaved.setVisibility(View.VISIBLE);
        txtSavedDetails.setText("Registered Owner: " + cert.ownerName
                + "\nCertificate ID: " + cert.certificateId
                + "\nFile: " + cert.savedFileName);

        animateCardIn(cardVerdict);
        animateCardIn(cardSaved);
    }

    private void showAnalysisState(AiDetector.AnalysisResult result) {
        cardVerdict.setVisibility(View.VISIBLE);
        cardCertify.setVisibility(View.VISIBLE);
        cardSaved.setVisibility(View.GONE);

        StringBuilder signalsText = new StringBuilder();
        for (String r : result.reasons) {
            signalsText.append("✦  ").append(r).append("\n");
        }
        txtSignals.setText(signalsText.toString().trim());

        if (result.isAiGenerated) {
            cardVerdict.setBackgroundResource(R.drawable.bg_card_danger);
            txtVerdictBadge.setText("SYNTHESIS WARNING");
            txtVerdictBadge.setTextColor(getColor(R.color.rose_ink));
            txtVerdictTitle.setText(result.verdict);
            txtVerdictSubtitle.setText("AI Risk: " + result.aiScore + "/100 · " + result.confidenceLabel);
            authGauge.setScoreAnimated(result.aiScore, true);

            // Lock signing studio for AI-generated images!
            txtBlockNotice.setVisibility(View.VISIBLE);
            txtStudioSubtitle.setVisibility(View.GONE);
            btnTopLeft.setEnabled(false);
            btnTopRight.setEnabled(false);
            btnStyleGlass.setEnabled(false);
            btnStyleEmblem.setEnabled(false);
            btnStyleStamp.setEnabled(false);
            seekBadgeScale.setEnabled(false);
            edtOwnerName.setEnabled(false);
            btnMarkAndCertify.setEnabled(false);
            btnMarkAndCertify.setBackgroundResource(R.drawable.btn_disabled);
            btnMarkAndCertify.setTextColor(getColor(R.color.ink_muted));
            btnMarkAndCertify.setText("Locked — AI Image Cannot Be Signed");
            liveBadgeOverlay.setVisibility(View.GONE);
        } else {
            cardVerdict.setBackgroundResource(R.drawable.bg_card_verified);
            txtVerdictBadge.setText("PASSED OFFLINE CHECK");
            txtVerdictBadge.setTextColor(getColor(R.color.teal_ink));
            txtVerdictTitle.setText(result.verdict);
            txtVerdictSubtitle.setText("Authenticity: " + result.getAuthenticityScore() + "% · " + result.confidenceLabel);
            authGauge.setScoreAnimated(result.getAuthenticityScore(), false);

            // Enable creative Signature Studio!
            txtBlockNotice.setVisibility(View.GONE);
            txtStudioSubtitle.setVisibility(View.VISIBLE);
            btnTopLeft.setEnabled(true);
            btnTopRight.setEnabled(true);
            btnStyleGlass.setEnabled(true);
            btnStyleEmblem.setEnabled(true);
            btnStyleStamp.setEnabled(true);
            seekBadgeScale.setEnabled(true);
            edtOwnerName.setEnabled(true);
            btnMarkAndCertify.setEnabled(true);
            btnMarkAndCertify.setBackgroundResource(R.drawable.btn_primary);
            btnMarkAndCertify.setTextColor(Color.WHITE);
            btnMarkAndCertify.setText(R.string.mark_and_certify);
            updateCornerButtons();
            updateStyleButtons();
            updateLiveBadgePreview(true);
        }

        animateCardIn(cardVerdict);
        animateCardIn(cardCertify);
    }

    private void markAndCreateCertificate() {
        if (currentBitmap == null || currentResult == null) return;
        if (currentResult.isAiGenerated) {
            Toast.makeText(this, "AI-generated images cannot receive an Orilux mark.", Toast.LENGTH_SHORT).show();
            return;
        }

        String ownerName = edtOwnerName.getText().toString().trim();
        if (ownerName.isEmpty()) {
            edtOwnerName.setError("Please enter the artist or owner name");
            edtOwnerName.requestFocus();
            return;
        }

        btnMarkAndCertify.setEnabled(false);
        scanProgress.setVisibility(View.VISIBLE);
        liveBadgeOverlay.setVisibility(View.GONE);

        final Bitmap src = currentBitmap;
        final String corner = selectedCorner;
        final String style = selectedStyle;
        final int scalePercent = selectedScalePercent;
        final int aiScore = currentResult.aiScore;
        final String origSha = currentSha256;
        final String origFile = currentFileName;

        executor.execute(() -> {
            try {
                CertificateData cert = CertificateData.createNew(ownerName, corner, style, aiScore, origSha, origFile);
                String certJson = cert.toJson();

                Bitmap work = src;
                int maxSide = Math.max(src.getWidth(), src.getHeight());
                if (maxSide > 4096) {
                    float s = 4096f / maxSide;
                    work = Bitmap.createScaledBitmap(src,
                            Math.round(src.getWidth() * s),
                            Math.round(src.getHeight() * s),
                            true);
                }

                // Stamp the authentic Orilux logo in the chosen style, corner, and scale!
                Bitmap stamped = LogoStamper.stampCornerBadge(this, work, corner, style, ownerName, scalePercent);

                // Dual-embed Owner Certificate invisibly from the bottom row upward
                Bitmap watermarked = StegoCodec.embed(stamped, certJson);
                Bitmap finalBitmap = watermarked != null ? watermarked : stamped;

                ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut);
                byte[] rawPng = pngOut.toByteArray();

                // Also embed in PNG tEXt chunk ("OriluxCert")
                byte[] finalPng = PngChunkCodec.embedCertificate(rawPng, certJson);

                ImageSaver.SaveResult saveResult = ImageSaver.saveCertifiedPng(this, finalPng, cert.savedFileName);
                String outputSha = CertificateStore.sha256Hex(finalPng);

                cert.detectedVia = "Invisible Pixel Seal + PNG Provenance";
                certStore.saveCertificate(cert, outputSha);
                certStore.saveBadgePrefs(style, scalePercent);

                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnMarkAndCertify.setEnabled(true);
                    lastSavedCert = cert;
                    lastSavedUri = saveResult.uri;

                    imgPreview.setImageBitmap(finalBitmap);
                    cardCertify.setVisibility(View.GONE);
                    cardSaved.setVisibility(View.VISIBLE);
                    txtSavedDetails.setText(
                            "Owner: " + cert.ownerName + "\n"
                                    + "Certificate ID: " + cert.certificateId + "\n"
                                    + "Style: " + cert.getStyleLabel() + " · " + cert.getCornerLabel() + "\n"
                                    + "Saved to: " + saveResult.displayPath
                    );
                    animateCardIn(cardSaved);
                    updateVaultCount();

                    showOwnerCertificateDialog(cert, "Certificate Issued!");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    scanProgress.setVisibility(View.GONE);
                    btnMarkAndCertify.setEnabled(true);
                    updateLiveBadgePreview(false);
                    Toast.makeText(this, "Could not save certified artwork: " + e.getMessage(), Toast.LENGTH_LONG).show();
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

        View root = dialog.findViewById(android.R.id.content);
        if (root != null) {
            root.setScaleX(0.86f);
            root.setScaleY(0.86f);
            root.setAlpha(0f);
            root.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(300)
                    .setInterpolator(new OvershootInterpolator(1.6f)).start();
        }

        TextView dlgTitle = dialog.findViewById(R.id.dlgTitle);
        TextView dlgOwnerName = dialog.findViewById(R.id.dlgOwnerName);
        TextView dlgDetails = dialog.findViewById(R.id.dlgDetails);
        Button btnShare = dialog.findViewById(R.id.btnDlgShare);
        Button btnClose = dialog.findViewById(R.id.btnDlgClose);

        dlgTitle.setText(titleText);
        dlgOwnerName.setText(cert.ownerName);

        String shortHash = (cert.imageSha256 != null && cert.imageSha256.length() >= 14)
                ? cert.imageSha256.substring(0, 14) + "…"
                : "N/A";

        String details = "Certificate ID:   " + cert.certificateId + "\n"
                + "Issued On:   " + cert.formattedDate + "\n"
                + "Badge Mark:   " + cert.getStyleLabel() + " · " + cert.getCornerLabel() + "\n"
                + "Authenticity:   " + cert.getAuthenticityScore() + "% (Passed)\n"
                + "File Name:   " + cert.savedFileName + "\n"
                + "Fingerprint:   " + shortHash + "\n"
                + "Verified Via:   " + (cert.detectedVia != null ? cert.detectedVia : "Embedded Seal");
        dlgDetails.setText(details);

        btnShare.setVisibility(lastSavedUri != null ? View.VISIBLE : View.GONE);
        btnShare.setOnClickListener(v -> shareCurrentImage());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void shareCurrentImage() {
        if (lastSavedUri == null) {
            Toast.makeText(this, "No certified image ready to share yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("image/png");
            share.putExtra(Intent.EXTRA_STREAM, lastSavedUri);
            if (lastSavedCert != null) {
                share.putExtra(Intent.EXTRA_TEXT,
                        "Orilux Certified Original by " + lastSavedCert.ownerName + " (" + lastSavedCert.certificateId + ")");
            }
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share Certified Artwork"));
        } catch (Exception e) {
            Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showVaultDialog() {
        List<CertificateData> certs = certStore.getAllCertificates();
        if (certs.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Orilux Certificate Vault")
                    .setMessage("Your atelier vault is empty.\n\nVerify a real photo, style your Orilux badge, and enter an owner name to issue your first Certificate of Provenance.")
                    .setPositiveButton("Close", null)
                    .show();
            return;
        }

        String[] items = new String[certs.size()];
        for (int i = 0; i < certs.size(); i++) {
            CertificateData c = certs.get(i);
            items[i] = c.ownerName + "  ·  " + c.certificateId + "\n" + c.formattedDate + " · " + c.getStyleLabel() + " (" + c.getCornerLabel() + ")";
        }

        new AlertDialog.Builder(this)
                .setTitle("Orilux Vault (" + certs.size() + " Certificates)")
                .setItems(items, (d, which) -> showOwnerCertificateDialog(certs.get(which), "Vault Certificate"))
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
        String name = "artwork";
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
        if (floatAnim != null) floatAnim.cancel();
        if (scanAnim != null) scanAnim.cancel();
        executor.shutdown();
    }
}
