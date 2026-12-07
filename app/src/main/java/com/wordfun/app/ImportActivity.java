package com.wordfun.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 导入自己的单词：拍照识别 / 相册选图 / 文件（txt、csv）/ 教材挑选 / 纯文本粘贴。
 * 拍照与相册走 ML Kit 离线文字识别（模型在 APK 里，不需要联网），
 * 识别结果先放进可编辑的文本框，确认后再导入，避免认错字。
 */
public class ImportActivity extends Activity {

    private static final int REQ_CAMERA = 1, REQ_GALLERY = 2, REQ_PERM = 3, REQ_FILE = 4,
            REQ_CAMERA_THUMB = 5;
    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int TEAL = 0xFF4ECDC4, PURPLE = 0xFFA78BFA, AMBER = 0xFFFFD166;
    private static final int GREEN = 0xFF43C77A;

    private LinearLayout area;
    private EditText preview;
    private TextView result;
    private Uri cameraUri;

    /** 自动识别相关：保留当前图片位图，方便「再识别一次」。 */
    private Bitmap lastBmp;
    private TextRecognizer recognizer;
    private TextView ocrState;
    private EditText ocrBox;
    private TextView ocrCount;

    /** 看图录词时，本次已录入的词（word + meaning），用于实时回显。 */
    private final List<String[]> typed = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(PAPER);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 24));

        LinearLayout head = Ui.row(this);
        TextView back = Ui.text(this, "<", 24, INK);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setOnClickListener(v -> finish());
        head.addView(back, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40), 0));
        TextView title = Ui.text(this, "导入我的单词", 19, INK);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        area = Ui.col(this);
        scroll.addView(area, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        showMenu();
    }

    private void showMenu() {
        area.removeAllViews();

        LinearLayout card = Ui.col(this);
        Ui.round(card, WHITE, 20);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        card.addView(Ui.text(this, "选择导入方式", 17, INK));
        TextView tip = Ui.text(this, "导入一次，11 个小游戏和针对性训练都会自动用这批词，不用再单独导入",
                12, MUTED);
        card.addView(tip);

        Button camera = Ui.button(this, "📷 拍照 · 自动识别单词表", CORAL, WHITE, 15);
        camera.setOnClickListener(v -> takePhoto());
        card.addView(camera);

        Button gallery = Ui.button(this, "🖼 从相册选图片 · 自动识别", TEAL, WHITE, 15);
        gallery.setOnClickListener(v -> pickImage());
        card.addView(gallery);

        Button file = Ui.button(this, "📄 从文件导入（.txt / .csv）", 0xFF7ED0C4, WHITE, 15);
        file.setOnClickListener(v -> pickFile());
        card.addView(file);

        Button book = Ui.button(this, "📚 从教材挑选（小学精通版 8 册 / 初中 / 高中）", PURPLE, WHITE, 15);
        book.setOnClickListener(v -> showBooks());
        card.addView(book);

        Button mine = Ui.button(this, "管理我的词库", AMBER, INK, 15);
        mine.setOnClickListener(v -> showMine());
        card.addView(mine);

        Button train = Ui.button(this, "🎯 针对性训练：设置词汇与句子", 0xFFF0E9FF, INK, 15);
        train.setOnClickListener(v -> startActivity(
                new android.content.Intent(this, TrainActivity.class)));
        card.addView(train);
        area.addView(card);

        LinearLayout card2 = Ui.col(this);
        Ui.round(card2, WHITE, 20);
        card2.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        TextView lab = Ui.text(this, "直接粘贴 / 打字（每行一个，可带中文意思）", 13, INK);
        lab.setGravity(Gravity.LEFT);
        card2.addView(lab);
        preview = new EditText(this);
        preview.setHint("例如：\napple 苹果\nbanana 香蕉\nruler 尺子");
        preview.setMinLines(5);
        preview.setGravity(Gravity.TOP | Gravity.LEFT);
        preview.setTextSize(15);
        Ui.round(preview, 0xFFF7F3FA, 12);
        preview.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        card2.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
        result = Ui.text(this, "", 12, MUTED);
        result.setGravity(Gravity.LEFT);
        card2.addView(result);
        Button add = Ui.button(this, "导入这些单词", CORAL, WHITE, 14);
        add.setOnClickListener(v -> importText());
        card2.addView(add);
        area.addView(card2);
    }

    /* ---------------- 拍照：写入系统相册的临时条目，无需 FileProvider ---------------- */

    private void takePhoto() {
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM);
            return;
        }
        // Android 11+ 不能再用 resolveActivity 判断（包可见性限制会误判成「没有相机」），
        // 直接启动、失败再兜底，这才是能真正调起来相机的写法。
        try {
            cameraUri = newImageUri();
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            if (cameraUri != null) {
                i.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(i, REQ_CAMERA);
            } else {
                // 存不进相册（少数机型 / 存储已满）时，退回缩略图模式，起码能拍
                startActivityForResult(i, REQ_CAMERA_THUMB);
            }
        } catch (ActivityNotFoundException e) {
            toast("这台手机没有相机应用，请改用「从相册选图片」或「从文件导入」");
        } catch (Exception e) {
            toast("相机启动失败：" + e.getMessage());
        }
    }

    private Uri newImageUri() {
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "wordfun_" + System.currentTimeMillis() + ".jpg");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cv.put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis());
            if (Build.VERSION.SDK_INT >= 29) {
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/WordFun");
                cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            return getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == REQ_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) takePhoto();
            else toast("没有存储权限，请改用相册选图");
        }
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(i, "选择图片"), REQ_GALLERY);
    }

    /* ---------------- 文件导入：txt / csv ---------------- */

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/plain", "text/csv", "text/comma-separated-values",
                "application/csv", "application/vnd.ms-excel", "application/octet-stream"});
        try {
            startActivityForResult(Intent.createChooser(i, "选择词表文件"), REQ_FILE);
        } catch (Exception e) {
            toast("没有可用的文件选择器：" + e.getMessage());
        }
    }

    private String fileName(Uri uri) {
        String name = null;
        try (android.database.Cursor c = getContentResolver()
                .query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {}
        return name == null ? "所选文件" : name;
    }

    /** 读文本文件：先按 UTF-8 解，出现乱码再按 GBK 解（国内不少词表是 GBK）。 */
    private String readText(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > 8 * 1024 * 1024) break;
            }
            byte[] b = bos.toByteArray();
            String s = new String(b, "UTF-8");
            if (s.indexOf('\uFFFD') >= 0) {
                try { s = new String(b, "GBK"); } catch (Exception ignored) {}
            }
            return s.replace("\uFEFF", "");
        } catch (Exception e) {
            return null;
        }
    }

    private void importFile(Uri uri) {
        String text = readText(uri);
        if (TextUtils.isEmpty(text)) {
            toast("文件读不出来，换一个 txt / csv 文件试试");
            return;
        }
        List<String[]> pairs = parsePairs(text);
        if (pairs.isEmpty()) {
            toast("文件里没有找到英文单词");
            return;
        }
        int n = savePairs(pairs);
        String name = fileName(uri);
        toast("已从「" + name + "」导入 " + n + " 个单词");
        area.removeAllViews();
        showMenu();
        if (result != null) {
            result.setText("已从「" + name + "」导入 " + n + " 个单词，去玩游戏吧");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) return;

        if (req == REQ_FILE) {
            if (data != null && data.getData() != null) importFile(data.getData());
            return;
        }
        if (req == REQ_CAMERA_THUMB) {
            Bitmap thumb = null;
            if (data != null && data.getExtras() != null) {
                Object o = data.getExtras().get("data");
                if (o instanceof Bitmap) thumb = (Bitmap) o;
            }
            if (thumb == null) { toast("没有拍到照片"); return; }
            lastBmp = thumb;
            showPhoto(null);
            return;
        }

        Uri uri = null;
        if (req == REQ_CAMERA) uri = cameraUri;
        else if (req == REQ_GALLERY && data != null) uri = data.getData();
        if (uri == null) { toast("没有拿到图片"); return; }
        if (req == REQ_CAMERA) finishPending(uri);
        showPhotoUri(uri);
    }

    /** Android 10+ 拍照后要把 IS_PENDING 清掉，照片才会真正落到相册。 */
    private void finishPending(Uri uri) {
        if (Build.VERSION.SDK_INT < 29) return;
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, cv, null, null);
        } catch (Exception ignored) {}
    }

    /** 解码图片并按需缩小，避免大图占满内存。 */
    private Bitmap decode(Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            int scale = 1;
            while (o.outWidth / (scale * 2) >= 1600) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(in, null, o2);
            }
        } catch (Exception e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    private void showPhotoUri(Uri uri) {
        Bitmap bmp = decode(uri);
        if (bmp == null) { toast("图片读取失败，请换一张试试"); return; }
        lastBmp = bmp;
        showPhoto(uri);
    }

    /* ---------------- 图片页：自动识别 + 手动兜底 ---------------- */

    private void showPhoto(Uri uri) {
        final Bitmap bmp = lastBmp;
        if (bmp == null) { toast("图片读取失败，请换一张试试"); return; }

        area.removeAllViews();
        typed.clear();

        LinearLayout head = Ui.row(this);
        head.addView(backButton(v -> { lastBmp = null; showMenu(); }),
                Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        TextView back2 = Ui.text(this, "回到导入方式", 13, MUTED);
        back2.setGravity(Gravity.LEFT);
        back2.setOnClickListener(v -> { lastBmp = null; showMenu(); });
        head.addView(back2, Ui.lp(0, Ui.dp(this, 36), 1));
        area.addView(head);

        ImageView img = new ImageView(this);
        img.setImageBitmap(bmp);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Ui.round(img, WHITE, 14);
        int h = getResources().getConfiguration().smallestScreenWidthDp >= 600 ? 380 : 260;
        area.addView(img, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, h)));

        /* ---- 自动识别卡片 ---- */
        LinearLayout ocrCard = Ui.col(this);
        Ui.round(ocrCard, WHITE, 16);
        ocrCard.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));

        ocrState = Ui.text(this, "正在识别图片里的英文单词…", 12, MUTED);
        ocrState.setGravity(Gravity.LEFT);
        ocrCard.addView(ocrState);

        ocrBox = new EditText(this);
        ocrBox.setHint("识别结果会出现在这里，可以改（每行：英文 中文）");
        ocrBox.setMinLines(6);
        ocrBox.setGravity(Gravity.TOP | Gravity.LEFT);
        ocrBox.setTextSize(15);
        Ui.round(ocrBox, 0xFFF7F3FA, 12);
        ocrBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        ocrCard.addView(ocrBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 140)));

        ocrCount = Ui.text(this, "", 12, MUTED);
        ocrCount.setGravity(Gravity.LEFT);
        ocrCard.addView(ocrCount);
        ocrBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                int n = parsePairs(s.toString()).size();
                ocrCount.setText(n > 0 ? "待导入 " + n + " 个单词" : "还没有可导入的单词");
            }
        });

        LinearLayout btnRow = Ui.row(this);
        Button learn = Ui.button(this, "导入识别结果", CORAL, WHITE, 14);
        learn.setOnClickListener(v -> {
            List<String[]> pairs = parsePairs(ocrBox.getText().toString());
            if (pairs.isEmpty()) { toast("没有可导入的单词，先在框里补全"); return; }
            int n = savePairs(pairs);
            toast("成功导入 " + n + " 个单词");
            lastBmp = null;
            showMenu();
        });
        Button again = Ui.button(this, "再识别一次", 0xFFF0EAF5, INK, 13);
        again.setOnClickListener(v -> startOcr());
        btnRow.addView(learn, Ui.lp(0, Ui.dp(this, 48), 1));
        btnRow.addView(Ui.text(this, " ", 8, INK), Ui.lp(Ui.dp(this, 6), Ui.dp(this, 48), 0));
        btnRow.addView(again, Ui.lp(0, Ui.dp(this, 48), 1));
        ocrCard.addView(btnRow);
        area.addView(ocrCard);

        /* ---- 手动兜底卡片 ---- */
        LinearLayout inputCard = Ui.col(this);
        Ui.round(inputCard, WHITE, 16);
        inputCard.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        TextView mtip = Ui.text(this, "识别不准？照着图片一行一行打也行，打的过程就是记一遍", 12, MUTED);
        mtip.setGravity(Gravity.LEFT);
        inputCard.addView(mtip);

        final EditText wordIn = new EditText(this);
        wordIn.setHint("打出图片上的英文单词");
        wordIn.setSingleLine(true);
        wordIn.setTextSize(16);
        Ui.round(wordIn, 0xFFF7F3FA, 12);
        wordIn.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        inputCard.addView(wordIn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        final EditText zhIn = new EditText(this);
        zhIn.setHint("中文意思（自动带出，可修改）");
        zhIn.setSingleLine(true);
        zhIn.setTextSize(14);
        Ui.round(zhIn, 0xFFF7F3FA, 12);
        zhIn.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        inputCard.addView(zhIn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        final TextView feed = Ui.text(this, "已录入 0 个", 12, MUTED);
        feed.setGravity(Gravity.LEFT);
        inputCard.addView(feed);

        wordIn.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                String w = s.toString().trim();
                if (w.length() < 2) return;
                String auto = WordRepo.get(ImportActivity.this).lookup(w);
                if (!auto.isEmpty() && zhIn.getText().toString().trim().isEmpty()) {
                    zhIn.setText(auto);
                }
            }
        });

        Button addOne = Ui.button(this, "记下这个单词", CORAL, WHITE, 14);
        addOne.setOnClickListener(v -> {
            String w = wordIn.getText().toString().trim().replaceAll("[^A-Za-z' -]", "");
            if (w.isEmpty()) { toast("请先打出单词"); return; }
            String zh = zhIn.getText().toString().trim();
            typed.add(new String[]{w, zh});
            feed.setText("已录入 " + typed.size() + " 个：" + tail());
            wordIn.setText("");
            zhIn.setText("");
            wordIn.requestFocus();
        });
        inputCard.addView(addOne);

        Button done = Ui.button(this, "录完了，导入并开始训练", TEAL, WHITE, 14);
        done.setOnClickListener(v -> {
            if (typed.isEmpty()) { toast("还没有录入单词"); return; }
            int n = savePairs(new ArrayList<>(typed));
            toast("成功导入 " + n + " 个单词");
            typed.clear();
            lastBmp = null;
            showMenu();
        });
        inputCard.addView(done);
        area.addView(inputCard);

        startOcr();
    }

    /* ---------------- 离线文字识别 ---------------- */

    private void startOcr() {
        if (lastBmp == null || ocrState == null) return;
        ocrState.setTextColor(MUTED);
        ocrState.setText("正在识别图片里的英文单词…");
        try {
            if (recognizer == null) {
                recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            }
            InputImage image = InputImage.fromBitmap(lastBmp, 0);
            recognizer.process(image)
                    .addOnSuccessListener(this, r -> onOcrText(r.getText()))
                    .addOnFailureListener(this, e ->
                            ocrState.setText("自动识别失败（" + e.getMessage() + "），用下面的手动录入也行"));
        } catch (Throwable t) {
            ocrState.setText("这台手机暂时不能自动识别，用下面的手动录入也行");
        }
    }

    private void onOcrText(String raw) {
        if (ocrState == null || ocrBox == null) return;
        List<String[]> pairs = parsePairs(raw);
        if (pairs.isEmpty()) {
            ocrState.setText("没认出单词来：把单词表拍正、离近一点再试，或在下面手动打");
            return;
        }
        ocrBox.setText(toLines(pairs));
        ocrState.setTextColor(GREEN);
        ocrState.setText("识别到 " + pairs.size() + " 个单词 —— 改好框里的内容，再点「导入识别结果」");
    }

    private String toLines(List<String[]> pairs) {
        StringBuilder sb = new StringBuilder();
        for (String[] p : pairs) {
            sb.append(p[0]);
            if (p[1] != null && !p[1].isEmpty()) sb.append("  ").append(p[1]);
            sb.append("\n");
        }
        return sb.toString();
    }

    private String tail() {
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, typed.size() - 6); i < typed.size(); i++) {
            if (sb.length() > 0) sb.append("、");
            sb.append(typed.get(i)[0]);
        }
        return sb.toString();
    }

    /* ---------------- 纯文本批量导入 ---------------- */

    /** 解析「英文 中文」成对文本，也支持纯英文列表。 */
    private List<String[]> parsePairs(String text) {
        List<String[]> out = new ArrayList<>();
        if (text == null) return out;
        String[] lines = text.split("[\\r\\n]+");
        for (String line : lines) {
            String s = line.trim().replaceAll("^[-•*\\d.\\s]+", "");
            if (s.isEmpty()) continue;
            boolean hasChinese = s.matches(".*[\\u4e00-\\u9fa5].*");
            if (hasChinese) {
                java.util.regex.Matcher em = java.util.regex.Pattern
                        .compile("^([A-Za-z][A-Za-z' -]{0,39}?)(?:[\\t,，:：=]+|\\s{2,}|\\s+|$)")
                        .matcher(s);
                if (em.find()) {
                    String word = em.group(1).trim();
                    String meaning = s.substring(em.end())
                            .replaceAll("^[-—:：=,\\s]+", "").trim();
                    if (word.matches("[A-Za-z][A-Za-z' -]{0,39}"))
                        out.add(new String[]{word, meaning});
                }
            } else {
                for (String part : s.split("[\\s,;，；]+")) {
                    String w = part.replaceAll("[^A-Za-z'-]", "");
                    if (w.matches("[A-Za-z][A-Za-z'-]{0,39}")) out.add(new String[]{w, ""});
                }
            }
        }
        return out;
    }

    /** 统一入库：没有中文意思的，用内置 7000 词库自动补上。 */
    private int savePairs(List<String[]> pairs) {
        WordRepo repo = WordRepo.get(this);
        List<String[]> filled = new ArrayList<>();
        for (String[] p : pairs) {
            String zh = p[1] == null ? "" : p[1].trim();
            if (zh.isEmpty()) {
                String auto = repo.lookup(p[0]);
                if (!auto.isEmpty()) zh = auto;
            }
            filled.add(new String[]{p[0], zh});
        }
        return repo.addCustomPairs(filled);
    }

    private void importText() {
        if (preview == null) return;
        String t = preview.getText().toString();
        if (TextUtils.isEmpty(t.trim())) { toast("请先粘贴或输入单词"); return; }
        List<String[]> pairs = parsePairs(t);
        if (pairs.isEmpty()) { toast("没有可导入的英文单词"); return; }
        int n = savePairs(pairs);
        toast("成功导入 " + n + " 个单词");
        if (result != null)
            result.setText("已导入 " + n + " 个单词（有中文意思的可直接做英译汉 / 汉译英训练）");
    }

    /* ---------------- 我的词库 ---------------- */
    private void showMine() {
        area.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.addView(backButton(v -> showMenu()), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, "我的词库（可改中文意思）", 16, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        area.addView(head);

        final WordRepo repo = WordRepo.get(this);
        if (repo.custom().isEmpty()) {
            area.addView(Ui.text(this, "还没有导入单词，先拍照或从教材挑选吧", 13, MUTED));
            return;
        }
        for (int i = 0; i < repo.custom().size(); i++) {
            final int idx = i;
            final GameWord w = repo.custom().get(i);
            LinearLayout row = Ui.row(this);
            Ui.round(row, WHITE, 14);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = Ui.dp(this, 6);
            row.setLayoutParams(rp);
            TextView en = Ui.text(this, w.word, 14, INK);
            en.setGravity(Gravity.LEFT);
            row.addView(en, Ui.lp(Ui.dp(this, 92), Ui.dp(this, 44), 0));
            final EditText zh = new EditText(this);
            zh.setHint("中文意思");
            zh.setText(w.meaning == null ? "" : w.meaning);
            zh.setSingleLine(true);
            zh.setTextSize(13);
            zh.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) repo.setMeaning(idx, zh.getText().toString().trim());
            });
            row.addView(zh, Ui.lp(0, Ui.dp(this, 44), 1));
            Button sayBtn = Ui.textButton(this, "🔊");
            sayBtn.setTextColor(TEAL);
            sayBtn.setBackgroundColor(Color.TRANSPARENT);
            sayBtn.setOnClickListener(v -> Speaker.get(this).say(w.word));
            row.addView(sayBtn, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 44), 0));
            Button del = Ui.textButton(this, "删除");
            del.setTextColor(CORAL);
            del.setBackgroundColor(Color.TRANSPARENT);
            del.setOnClickListener(v -> { repo.removeCustom(idx); showMine(); });
            row.addView(del, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44), 0));
            area.addView(row);
        }
    }

    /* ---------------- 教材挑选 ---------------- */
    private void showBooks() {
        area.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.addView(backButton(v -> showMenu()), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, "教材词库 · " + WordRepo.get(this).books().size() + " 册", 16, INK),
                Ui.lp(0, Ui.dp(this, 36), 1));
        area.addView(head);
        for (WordRepo.Book b : WordRepo.get(this).books()) {
            LinearLayout row = Ui.row(this);
            Ui.round(row, WHITE, 14);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 54));
            p.bottomMargin = Ui.dp(this, 6);
            row.setLayoutParams(p);
            TextView t = Ui.text(this, b.title + "  ·  " + b.count + " 词", 13, INK);
            t.setGravity(Gravity.LEFT);
            row.addView(t, Ui.lp(0, Ui.dp(this, 54), 1));
            row.addView(Ui.text(this, ">", 18, MUTED), Ui.lp(Ui.dp(this, 24), Ui.dp(this, 54), 0));
            row.setOnClickListener(v -> showUnits(b));
            area.addView(row);
        }
    }

    private void showUnits(WordRepo.Book b) {
        area.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.addView(backButton(v -> showBooks()), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, b.title, 16, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        area.addView(head);
        for (final String unit : b.unitTitles) {
            List<GameWord> ws = b.units.get(unit);
            int n = ws == null ? 0 : ws.size();
            LinearLayout row = Ui.row(this);
            Ui.round(row, WHITE, 14);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
            p.bottomMargin = Ui.dp(this, 6);
            row.setLayoutParams(p);
            TextView t = Ui.text(this, unit + "  ·  " + n + " 词", 13, INK);
            t.setGravity(Gravity.LEFT);
            row.addView(t, Ui.lp(0, Ui.dp(this, 48), 1));
            row.setOnClickListener(v -> showUnitWords(b, unit, ws));
            area.addView(row);
        }
    }

    private void showUnitWords(WordRepo.Book b, String unit, List<GameWord> words) {
        area.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.addView(backButton(v -> showUnits(b)), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, b.title + " · " + unit, 14, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        area.addView(head);

        final List<CheckBox> boxes = new ArrayList<>();
        final List<GameWord> rows = new ArrayList<>();
        if (words != null) {
            for (GameWord w : words) {
                CheckBox cb = new CheckBox(this);
                cb.setText(w.word + "  " + (w.meaning == null ? "" : w.meaning));
                cb.setTextSize(13);
                cb.setGravity(Gravity.LEFT);
                // 勾选时顺便听一遍发音（全选/反选是程序改状态，不会触发这里）
                cb.setOnClickListener(v -> {
                    if (cb.isChecked()) Speaker.get(this).say(w.word);
                });
                boxes.add(cb);
                rows.add(w);
            }
        }

        // ---- 顶部工具条：全选 / 反选 / 清空 + 已选计数（不用一个个点）----
        final int totalWords = boxes.size();
        final TextView counter = Ui.text(this, "", 12, MUTED);
        counter.setGravity(Gravity.LEFT);

        LinearLayout tools = Ui.row(this);
        Button selAll = Ui.textButton(this, "全选");
        selAll.setTextColor(TEAL);
        Button invert = Ui.textButton(this, "反选");
        invert.setTextColor(PURPLE);
        Button clear = Ui.textButton(this, "清空");
        clear.setTextColor(MUTED);
        tools.addView(selAll, Ui.lp(0, Ui.dp(this, 40), 1));
        tools.addView(invert, Ui.lp(0, Ui.dp(this, 40), 1));
        tools.addView(clear, Ui.lp(0, Ui.dp(this, 40), 1));
        area.addView(tools);

        final Runnable refresh = () -> {
            int n = 0;
            for (CheckBox cb : boxes) if (cb.isChecked()) n++;
            counter.setText("已选 " + n + " / " + totalWords + " 个单词");
        };
        for (CheckBox cb : boxes) cb.setOnCheckedChangeListener((v, checked) -> refresh.run());

        selAll.setOnClickListener(v -> {
            for (CheckBox cb : boxes) cb.setChecked(true);
            refresh.run();
        });
        invert.setOnClickListener(v -> {
            for (CheckBox cb : boxes) cb.setChecked(!cb.isChecked());
            refresh.run();
        });
        clear.setOnClickListener(v -> {
            for (CheckBox cb : boxes) cb.setChecked(false);
            refresh.run();
        });

        area.addView(counter);

        // 一键把整个单元加进词库，连点选都省了
        Button oneTap = Ui.button(this, "整个单元全部导入（" + totalWords + " 词）", TEAL, WHITE, 14);
        oneTap.setOnClickListener(v -> importSelected(boxes, rows, true));
        area.addView(oneTap);

        for (CheckBox cb : boxes) {
            area.addView(cb, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));
        }

        Button add = Ui.button(this, "导入选中单词（带中文意思）", CORAL, WHITE, 14);
        add.setOnClickListener(v -> importSelected(boxes, rows, false));
        area.addView(add);
        refresh.run();
    }

    /** 导入勾选的词；all 为 true 时忽略勾选状态，直接导入整个单元。 */
    private void importSelected(List<CheckBox> boxes, List<GameWord> rows, boolean all) {
        List<String[]> sel = new ArrayList<>();
        for (int i = 0; i < boxes.size() && i < rows.size(); i++) {
            if (all || boxes.get(i).isChecked()) {
                GameWord w = rows.get(i);
                sel.add(new String[]{w.word, w.meaning == null ? "" : w.meaning});
            }
        }
        if (sel.isEmpty()) { toast("还没有选中单词，点上面的「全选」试试"); return; }
        int n = WordRepo.get(this).addCustomPairs(sel);
        toast(n > 0 ? "已导入 " + n + " 个单词，所有小游戏都能用了" : "这些单词已经在词库里了");
        showMenu();
    }

    private TextView backButton(android.view.View.OnClickListener l) {
        TextView b = Ui.text(this, "<", 24, INK);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(l);
        return b;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onDestroy() {
        try { if (recognizer != null) recognizer.close(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
