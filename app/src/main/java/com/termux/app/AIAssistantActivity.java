package com.termux.app;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.terminal.TerminalSession;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AIAssistantActivity extends Activity {

    // GTermux Pro Dark Theme Colors
    private static final int COLOR_BG_MAIN = Color.parseColor("#0a0a0f");
    private static final int COLOR_BG_SECONDARY = Color.parseColor("#12121a");
    private static final int COLOR_ACCENT = Color.parseColor("#d97706");
    private static final int COLOR_USER_BUBBLE = Color.parseColor("#1c1c24");
    private static final int COLOR_TEXT_PRIMARY = Color.parseColor("#ececf0");
    private static final int COLOR_TEXT_SECONDARY = Color.parseColor("#8a8aa0");
    private static final int COLOR_BORDER = Color.parseColor("#242432");
    private static final int COLOR_CODE_BG = Color.parseColor("#050505");

    private ScrollView mScrollView;
    private LinearLayout mMessagesContainer;
    private EditText mInputEditText;
    private ImageButton mSendButton;
    private ProgressBar mLoadingIndicator;
    private Handler mMainHandler = new Handler(Looper.getMainLooper());

    private static class ChatMessage {
        String role;
        String content;
        ChatMessage(String r, String c) { role = r; content = c; }
    }
    
    // Persist chat history across activity recreation
    private static final List<ChatMessage> sChatHistory = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Setup Window
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(COLOR_BG_SECONDARY);
        window.setNavigationBarColor(COLOR_BG_MAIN);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(COLOR_BG_MAIN);

        // 1. Header
        LinearLayout header = new LinearLayout(this);
        header.setId(View.generateViewId());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(COLOR_BG_SECONDARY);
        header.setPadding(dpToPx(12), 0, dpToPx(12), 0);
        header.setElevation(dpToPx(4));
        RelativeLayout.LayoutParams headerLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(60));
        headerLp.addRule(RelativeLayout.ALIGN_PARENT_TOP);

        TextView backBtn = new TextView(this);
        backBtn.setText("❮");
        backBtn.setTextColor(COLOR_TEXT_PRIMARY);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        backBtn.setPadding(dpToPx(12), dpToPx(12), dpToPx(16), dpToPx(12));
        backBtn.setOnClickListener(v -> finish());
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("GTermux Pro AI");
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(null, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clearBtn = new TextView(this);
        clearBtn.setText("🗑");
        clearBtn.setTextColor(Color.parseColor("#ef4444"));
        clearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        clearBtn.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        clearBtn.setOnClickListener(v -> {
            sChatHistory.clear();
            mMessagesContainer.removeAllViews();
            showWelcomeMessage();
        });
        header.addView(clearBtn);

        TextView settingsBtn = new TextView(this);
        settingsBtn.setText("⚙️");
        settingsBtn.setTextColor(COLOR_TEXT_PRIMARY);
        settingsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        settingsBtn.setPadding(dpToPx(12), dpToPx(12), dpToPx(8), dpToPx(12));
        settingsBtn.setOnClickListener(v -> showSettingsDialog());
        header.addView(settingsBtn);

        root.addView(header, headerLp);

        // 2. Footer (Input Area)
        LinearLayout footer = new LinearLayout(this);
        footer.setId(View.generateViewId());
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.BOTTOM);
        footer.setBackgroundColor(Color.parseColor("#08080c"));
        footer.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12));
        RelativeLayout.LayoutParams footerLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);

        LinearLayout inputWrapper = new LinearLayout(this);
        inputWrapper.setOrientation(LinearLayout.HORIZONTAL);
        inputWrapper.setGravity(Gravity.CENTER_VERTICAL);
        inputWrapper.setBackground(createRoundedDrawable(Color.parseColor("#12121a"), dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(1), COLOR_BORDER));
        inputWrapper.setPadding(dpToPx(16), dpToPx(4), dpToPx(8), dpToPx(4));
        LinearLayout.LayoutParams wrapperLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

        mInputEditText = new EditText(this);
        mInputEditText.setHint("Ask anything (scripts, commands)...");
        mInputEditText.setHintTextColor(COLOR_TEXT_SECONDARY);
        mInputEditText.setTextColor(COLOR_TEXT_PRIMARY);
        mInputEditText.setBackground(null);
        mInputEditText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mInputEditText.setMaxLines(5);
        mInputEditText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.topMargin = dpToPx(8);
        etLp.bottomMargin = dpToPx(8);
        inputWrapper.addView(mInputEditText, etLp);

        mLoadingIndicator = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        mLoadingIndicator.setVisibility(View.GONE);
        inputWrapper.addView(mLoadingIndicator, new LinearLayout.LayoutParams(dpToPx(36), dpToPx(36)));

        mSendButton = new ImageButton(this);
        mSendButton.setImageResource(android.R.drawable.ic_menu_send);
        mSendButton.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        mSendButton.setBackground(createRoundedDrawable(COLOR_ACCENT, dpToPx(20), dpToPx(20), dpToPx(20), dpToPx(20), 0, Color.TRANSPARENT));
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(dpToPx(36), dpToPx(36));
        sendLp.leftMargin = dpToPx(8);
        mSendButton.setLayoutParams(sendLp);
        mSendButton.setOnClickListener(v -> handleSend());
        inputWrapper.addView(mSendButton);

        footer.addView(inputWrapper, wrapperLp);
        root.addView(footer, footerLp);

        // 3. Chat Area
        mScrollView = new ScrollView(this);
        RelativeLayout.LayoutParams scrollLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        scrollLp.addRule(RelativeLayout.BELOW, header.getId());
        scrollLp.addRule(RelativeLayout.ABOVE, footer.getId());

        mMessagesContainer = new LinearLayout(this);
        mMessagesContainer.setOrientation(LinearLayout.VERTICAL);
        mMessagesContainer.setPadding(0, dpToPx(16), 0, dpToPx(16));
        
        LayoutTransition lt = new LayoutTransition();
        lt.disableTransitionType(LayoutTransition.CHANGE_APPEARING);
        mMessagesContainer.setLayoutTransition(lt);

        mScrollView.addView(mMessagesContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(mScrollView, scrollLp);

        setContentView(root);

        // Load History
        if (sChatHistory.isEmpty()) {
            showWelcomeMessage();
        } else {
            for (ChatMessage msg : sChatHistory) {
                if (msg.role.equals("user")) {
                    addUserBubble(msg.content);
                } else if (msg.role.equals("model")) {
                    LinearLayout aiContainer = addAIBubble();
                    renderMarkdown(aiContainer, msg.content, false);
                }
            }
            scrollToBottom();
        }
        
        mInputEditText.requestFocus();
    }

    private void showWelcomeMessage() {
        LinearLayout aiContainer = addAIBubble();
        String welcomeText = "Welcome to **GTermux Pro AI**! 🚀\n\n" +
                "I am your terminal-integrated intelligent assistant. I can help you with:\n" +
                "- Writing bash scripts and Makefiles\n" +
                "- Debugging server logs and compilation errors\n" +
                "- Providing quick run-in-terminal commands\n\n" +
                "Just ask a question or drop a snippet of code!";
        renderMarkdown(aiContainer, welcomeText, false);
    }

    private void handleSend() {
        String query = mInputEditText.getText().toString().trim();
        if (TextUtils.isEmpty(query)) return;

        mInputEditText.setText("");
        addUserBubble(query);
        sChatHistory.add(new ChatMessage("user", query));

        mSendButton.setEnabled(false);
        mSendButton.setVisibility(View.GONE);
        mLoadingIndicator.setVisibility(View.VISIBLE);

        LinearLayout aiContainer = addAIBubble();
        streamGemini(query, aiContainer);
    }

    private void addUserBubble(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8));

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackground(createRoundedDrawable(COLOR_USER_BUBBLE, dpToPx(16), dpToPx(16), dpToPx(4), dpToPx(16), dpToPx(1), COLOR_BORDER));
        bubble.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setLineSpacing(0, 1.4f);

        bubble.addView(tv);

        LinearLayout.LayoutParams bubbleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bubbleLp.leftMargin = dpToPx(48); 
        row.addView(bubble, bubbleLp);

        mMessagesContainer.addView(row);
        scrollToBottom();
    }

    private LinearLayout addAIBubble() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView icon = new TextView(this);
        icon.setText("✨"); 
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        header.addView(icon);

        TextView title = new TextView(this);
        title.setText("GTermux AI");
        title.setTextColor(COLOR_ACCENT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(dpToPx(8), 0, 0, 0);
        header.addView(title);

        row.addView(header);

        // Content
        LinearLayout contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dpToPx(24), dpToPx(8), 0, 0);

        row.addView(contentContainer);
        mMessagesContainer.addView(row);
        scrollToBottom();

        return contentContainer;
    }

    private void renderMarkdown(LinearLayout container, String text, boolean isStreaming) {
        container.removeAllViews();
        String[] parts = text.split("```", -1); 
        for (int i = 0; i < parts.length; i++) {
            if (i % 2 == 0) {
                // Text part
                if (!TextUtils.isEmpty(parts[i])) {
                    TextView tv = new TextView(this);
                    tv.setTextColor(COLOR_TEXT_PRIMARY);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                    tv.setLineSpacing(0, 1.4f);
                    tv.setText(parseInlineMarkdown(parts[i].trim()));
                    tv.setTextIsSelectable(true);

                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = dpToPx(8);
                    container.addView(tv, lp);
                }
            } else {
                // Code block part
                String codeBlock = parts[i];
                int newlineIdx = codeBlock.indexOf('\n');
                String lang = "";
                String code = codeBlock;
                if (newlineIdx != -1) {
                    lang = codeBlock.substring(0, newlineIdx).trim();
                    code = codeBlock.substring(newlineIdx + 1);
                }

                if (code.endsWith("\n")) code = code.substring(0, code.length() - 1);

                boolean isComplete = (i < parts.length - 1) || !isStreaming;
                View codeView = createCodeBlockView(lang, code, isComplete);
                container.addView(codeView);
            }
        }
    }

    private View createCodeBlockView(String lang, String code, boolean isComplete) {
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackground(createRoundedDrawable(COLOR_CODE_BG, dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(1), COLOR_BORDER));
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameLp.bottomMargin = dpToPx(12);
        frameLp.topMargin = dpToPx(4);
        frame.setLayoutParams(frameLp);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8));
        header.setBackground(createRoundedDrawable(Color.parseColor("#111118"), dpToPx(12), dpToPx(12), 0, 0, 0, Color.TRANSPARENT));

        TextView langTv = new TextView(this);
        langTv.setText(TextUtils.isEmpty(lang) ? "code" : lang.toLowerCase());
        langTv.setTextColor(COLOR_TEXT_SECONDARY);
        langTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        langTv.setTypeface(Typeface.create("monospace", Typeface.BOLD));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);

        TextView copyBtn = new TextView(this);
        copyBtn.setText("Copy");
        copyBtn.setTextColor(COLOR_TEXT_SECONDARY);
        copyBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        copyBtn.setPadding(dpToPx(12), dpToPx(4), dpToPx(12), dpToPx(4));
        copyBtn.setBackground(createRoundedDrawable(Color.parseColor("#1a1a24"), dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(1), COLOR_BORDER));
        copyBtn.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("code", code));
            Toast.makeText(this, "Code copied", Toast.LENGTH_SHORT).show();
        });

        TextView runBtn = new TextView(this);
        runBtn.setText("▶ Run");
        runBtn.setTextColor(COLOR_ACCENT);
        runBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        runBtn.setTypeface(null, Typeface.BOLD);
        runBtn.setPadding(dpToPx(12), dpToPx(4), dpToPx(12), dpToPx(4));
        runBtn.setBackground(createRoundedDrawable(Color.parseColor("#2a1a08"), dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(1), Color.parseColor("#4a2a08")));
        runBtn.setOnClickListener(v -> executeCodeInTermux(code));

        actions.addView(copyBtn);
        LinearLayout.LayoutParams runLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        runLp.leftMargin = dpToPx(8);
        actions.addView(runBtn, runLp);

        header.addView(langTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(actions);
        frame.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(COLOR_BORDER);
        frame.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));

        // Horizontal scrolling for code content
        HorizontalScrollView hScroll = new HorizontalScrollView(this);
        hScroll.setScrollbarFadingEnabled(false);

        TextView codeTv = new TextView(this);
        codeTv.setText(code + (isComplete ? "" : " ▋")); 
        codeTv.setTextColor(Color.parseColor("#e2b76a")); 
        codeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        codeTv.setTypeface(Typeface.MONOSPACE);
        codeTv.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        codeTv.setTextIsSelectable(true);

        hScroll.addView(codeTv);
        frame.addView(hScroll);

        return frame;
    }

    private SpannableStringBuilder parseInlineMarkdown(String text) {
        SpannableStringBuilder builder = new SpannableStringBuilder(text);
        
        parseRegex(builder, "\\*\\*(.*?)\\*\\*", new StyleSpan(Typeface.BOLD));
        parseRegex(builder, "\\*(.*?)\\*", new StyleSpan(Typeface.ITALIC));
        
        // Inline code 
        Pattern pattern = Pattern.compile("`(.*?)`");
        Matcher matcher = pattern.matcher(builder);
        int offset = 0;
        while (matcher.find()) {
            int start = matcher.start() - offset;
            int end = matcher.end() - offset;
            String group = matcher.group(1);
            
            builder.replace(start, end, " " + group + " ");
            end = start + group.length() + 2;
            
            builder.setSpan(new TypefaceSpan("monospace"), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            builder.setSpan(new ForegroundColorSpan(COLOR_ACCENT), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            builder.setSpan(new BackgroundColorSpan(Color.parseColor("#1a1a24")), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            
            offset += (matcher.group(0).length() - (group.length() + 2));
        }
        
        return builder;
    }

    private void parseRegex(SpannableStringBuilder builder, String regex, Object spanPrototype) {
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(builder);
        int offset = 0;
        while (matcher.find()) {
            int start = matcher.start() - offset;
            int end = matcher.end() - offset;
            String group = matcher.group(1);
            
            builder.replace(start, end, group);
            
            if (spanPrototype instanceof StyleSpan) {
                builder.setSpan(new StyleSpan(((StyleSpan) spanPrototype).getStyle()), start, start + group.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            offset += (matcher.group(0).length() - group.length());
        }
    }

    private void streamGemini(String userQuery, LinearLayout messageContainer) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                SharedPreferences prefs = getSharedPreferences("GTermuxAI", MODE_PRIVATE);
                String apiKey = prefs.getString("api_key", "");
                if (TextUtils.isEmpty(apiKey)) {
                    mMainHandler.post(() -> showErrorBubble("API Key is missing! Click ⚙️ Settings in the top right to configure your Gemini API Key."));
                    restoreInputState();
                    return;
                }
                
                String model = prefs.getString("model", "gemini-2.0-flash-exp");
                String sysPrompt = prefs.getString("system_prompt", "You are GTermux Pro AI, an expert Linux and terminal command assistant... Give brief answers and wrap commands in Markdown code blocks.");

                URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":streamGenerateContent?alt=sse&key=" + apiKey);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();

                String screenContext = getTerminalContext();
                String fullSysPrompt = sysPrompt + (TextUtils.isEmpty(screenContext) ? "" : ("\n\n[ACTIVE TERMINAL SCREEN CONTEXT]\n" + screenContext + "\n[END OF CONTEXT]"));
                JSONObject sysInst = new JSONObject();
                sysInst.put("parts", new JSONArray().put(new JSONObject().put("text", fullSysPrompt)));
                payload.put("system_instruction", sysInst);

                JSONArray contents = new JSONArray();
                for (ChatMessage msg : sChatHistory) {
                    if (msg.role.equals("user") || msg.role.equals("model")) {
                        contents.put(new JSONObject().put("role", msg.role)
                                .put("parts", new JSONArray().put(new JSONObject().put("text", msg.content))));
                    }
                }
                contents.put(new JSONObject().put("role", "user")
                        .put("parts", new JSONArray().put(new JSONObject().put("text", userQuery))));
                payload.put("contents", contents);

                OutputStream os = conn.getOutputStream();
                os.write(payload.toString().getBytes("UTF-8"));
                os.flush();
                os.close();

                int code = conn.getResponseCode();
                if (code != 200) {
                    BufferedReader errReader = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                    StringBuilder errSb = new StringBuilder();
                    String errLine;
                    while ((errLine = errReader.readLine()) != null) errSb.append(errLine);
                    String error = "HTTP " + code + "\n" + errSb.toString();
                    mMainHandler.post(() -> showErrorBubble(error));
                    restoreInputState();
                    return;
                }

                ChatMessage aiMsg = new ChatMessage("model", "");
                sChatHistory.add(aiMsg);

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                String line;
                StringBuilder responseBuilder = new StringBuilder();
                StringBuilder eventData = new StringBuilder();
                long lastUpdateTime = System.currentTimeMillis();

                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        eventData.append(line.substring(6)).append("\n");
                    } else if (line.isEmpty()) {
                        if (eventData.length() > 0) {
                            try {
                                JSONObject root = new JSONObject(eventData.toString());
                                JSONArray candidates = root.optJSONArray("candidates");
                                if (candidates != null && candidates.length() > 0) {
                                    JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
                                    if (content != null) {
                                        JSONArray parts = content.optJSONArray("parts");
                                        if (parts != null && parts.length() > 0) {
                                            String text = parts.getJSONObject(0).optString("text", "");
                                            responseBuilder.append(text);
                                            aiMsg.content = responseBuilder.toString();

                                            long now = System.currentTimeMillis();
                                            if (now - lastUpdateTime > 80) { // Limit frame rate to ~12 FPS for smooth UI
                                                lastUpdateTime = now;
                                                String currentText = responseBuilder.toString();
                                                mMainHandler.post(() -> {
                                                    renderMarkdown(messageContainer, currentText, true);
                                                    scrollToBottom();
                                                });
                                            }
                                        }
                                    }
                                }
                            } catch (Exception e) {}
                            eventData.setLength(0);
                        }
                    }
                }

                String finalText = responseBuilder.toString();
                mMainHandler.post(() -> {
                    renderMarkdown(messageContainer, finalText, false);
                    scrollToBottom();
                });
                restoreInputState();

            } catch (Exception e) {
                mMainHandler.post(() -> showErrorBubble(e.getMessage()));
                restoreInputState();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }
    
    private void restoreInputState() {
        mMainHandler.post(() -> {
            mSendButton.setEnabled(true);
            mSendButton.setVisibility(View.VISIBLE);
            mLoadingIndicator.setVisibility(View.GONE);
        });
    }

    private void showErrorBubble(String errorText) {
        LinearLayout aiContainer = addAIBubble();
        TextView tv = new TextView(this);
        tv.setText("⚠️ Error: " + errorText);
        tv.setTextColor(Color.parseColor("#ef4444"));
        tv.setBackground(createRoundedDrawable(Color.parseColor("#2a0808"), dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(1), Color.parseColor("#ef4444")));
        tv.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aiContainer.addView(tv, lp);
        scrollToBottom();
    }

    private String getTerminalContext() {
        try {
            TermuxActivity active = TermuxActivity.mActiveActivity;
            if (active != null) {
                TerminalSession session = active.getCurrentSession();
                if (session != null && session.getEmulator() != null && session.getEmulator().getScreen() != null) {
                    String fullTranscript = session.getEmulator().getScreen().getTranscriptText();
                    if (!TextUtils.isEmpty(fullTranscript)) {
                        if (fullTranscript.length() > 2500) {
                            return fullTranscript.substring(fullTranscript.length() - 2500);
                        } else {
                            return fullTranscript;
                        }
                    }
                }
            }
        } catch (Exception e) {}
        return "";
    }

    private void executeCodeInTermux(String code) {
        TermuxActivity active = TermuxActivity.mActiveActivity;
        if (active != null) {
            TerminalSession session = active.getCurrentSession();
            if (session != null && session.isRunning()) {
                session.write(code + "\n");
                Toast.makeText(this, "Executing in Termux...", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, TermuxActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(intent);
            } else {
                Toast.makeText(this, "No active terminal session", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "Termux is not running in the background", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSettingsDialog() {
        SharedPreferences prefs = getSharedPreferences("GTermuxAI", MODE_PRIVATE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));
        layout.setBackgroundColor(COLOR_BG_SECONDARY);

        TextView title = new TextView(this);
        title.setText("⚙️ AI Settings");
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(null, Typeface.BOLD);
        layout.addView(title);

        TextView keyLabel = new TextView(this);
        keyLabel.setText("Gemini API Key");
        keyLabel.setTextColor(COLOR_TEXT_SECONDARY);
        keyLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        keyLabel.setPadding(0, dpToPx(16), 0, dpToPx(4));
        layout.addView(keyLabel);

        EditText keyInput = new EditText(this);
        keyInput.setText(prefs.getString("api_key", ""));
        keyInput.setTextColor(COLOR_TEXT_PRIMARY);
        keyInput.setBackground(createRoundedDrawable(COLOR_BG_MAIN, dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(1), COLOR_BORDER));
        keyInput.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        keyInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        layout.addView(keyInput);

        TextView modelLabel = new TextView(this);
        modelLabel.setText("Model ID");
        modelLabel.setTextColor(COLOR_TEXT_SECONDARY);
        modelLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        modelLabel.setPadding(0, dpToPx(16), 0, dpToPx(4));
        layout.addView(modelLabel);

        EditText modelInput = new EditText(this);
        modelInput.setText(prefs.getString("model", "gemini-2.0-flash-exp"));
        modelInput.setTextColor(COLOR_TEXT_PRIMARY);
        modelInput.setBackground(createRoundedDrawable(COLOR_BG_MAIN, dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(1), COLOR_BORDER));
        modelInput.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        modelInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        layout.addView(modelInput);

        TextView sysLabel = new TextView(this);
        sysLabel.setText("System Prompt");
        sysLabel.setTextColor(COLOR_TEXT_SECONDARY);
        sysLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sysLabel.setPadding(0, dpToPx(16), 0, dpToPx(4));
        layout.addView(sysLabel);

        EditText sysInput = new EditText(this);
        sysInput.setText(prefs.getString("system_prompt", "You are GTermux Pro AI, an expert Linux and terminal command assistant. Always wrap commands in markdown code blocks."));
        sysInput.setTextColor(COLOR_TEXT_PRIMARY);
        sysInput.setBackground(createRoundedDrawable(COLOR_BG_MAIN, dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(1), COLOR_BORDER));
        sysInput.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        sysInput.setMinLines(4);
        sysInput.setGravity(Gravity.TOP);
        sysInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        layout.addView(sysInput);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(layout);
        builder.setPositiveButton("Save", (dialog, which) -> {
            prefs.edit()
                    .putString("api_key", keyInput.getText().toString().trim())
                    .putString("model", modelInput.getText().toString().trim())
                    .putString("system_prompt", sysInput.getText().toString().trim())
                    .apply();
            Toast.makeText(this, "Settings Saved", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", null);

        AlertDialog dialog = builder.create();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(createRoundedDrawable(COLOR_BG_SECONDARY, dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(1), COLOR_BORDER));
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(COLOR_ACCENT);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(COLOR_TEXT_SECONDARY);
    }

    private void scrollToBottom() {
        mMainHandler.postDelayed(() -> mScrollView.fullScroll(View.FOCUS_DOWN), 50);
    }

    private GradientDrawable createRoundedDrawable(int bgColor, int tl, int tr, int br, int bl, int strokeWidth, int strokeColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bgColor);
        shape.setCornerRadii(new float[]{
                tl, tl, tr, tr, br, br, bl, bl
        });
        if (strokeWidth > 0) {
            shape.setStroke(strokeWidth, strokeColor);
        }
        return shape;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
