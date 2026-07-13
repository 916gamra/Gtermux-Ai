package com.termux.app;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.termux.R;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AIAssistantDialog extends BottomSheetDialog {

    private final TermuxActivity mActivity;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    private LinearLayout mMessagesContainer;
    private NestedScrollView mScrollView;
    private EditText mInputEditText;
    private ImageButton mSendButton;
    private ProgressBar mProgressBar;

    // Chat history holding conversation turns for Gemini
    private final List<ChatMessage> mChatHistory = new ArrayList<>();

    private static class ChatMessage {
        final String role; // "user" or "model"
        final String text;

        ChatMessage(String role, String text) {
            this.role = role;
            this.text = text;
        }
    }

    public AIAssistantDialog(@NonNull TermuxActivity activity) {
        super(activity);
        this.mActivity = activity;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        if (window != null) {
            window.setDimAmount(0.4f);
        }

        // Set up the custom layout programmatically for maximum reliability and ease of styling
        View contentView = createDialogView();
        setContentView(contentView);

        // Configure BottomSheet to expand fully by default
        View bottomSheet = findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (bottomSheet != null) {
            BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            behavior.setSkipCollapsed(true);
        }

        // Welcome message
        addMessageBubble("model", "Hello! I am your Termux AI Assistant. 🚀\n\nI can help you write scripts, run Linux commands, and navigate your Termux environment.\n\nAsk me anything!");
    }

    private View createDialogView() {
        Context context = getContext();

        // Main container
        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(550) // Beautiful tall height for chat
        ));

        // Background Styling: Dark slate terminal colors
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.parseColor("#121212")); // Dark Slate
        background.setCornerRadii(new float[]{
                dpToPx(20), dpToPx(20), // Top Left
                dpToPx(20), dpToPx(20), // Top Right
                0, 0,                   // Bottom Right
                0, 0                    // Bottom Left
        });
        mainLayout.setBackground(background);

        // --- HEADER ---
        LinearLayout headerLayout = new LinearLayout(context);
        headerLayout.setOrientation(LinearLayout.HORIZONTAL);
        headerLayout.setGravity(Gravity.CENTER_VERTICAL);
        headerLayout.setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12));
        
        // Sparkle Icon
        ImageView headerIcon = new ImageView(context);
        headerIcon.setImageResource(R.drawable.ic_ai_assistant);
        headerIcon.setImageTintList(ColorStateList.valueOf(Color.parseColor("#BB86FC"))); // Cool Purple accent
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dpToPx(24), dpToPx(24));
        iconParams.rightMargin = dpToPx(10);
        headerIcon.setLayoutParams(iconParams);
        headerLayout.addView(headerIcon);

        // Title
        TextView titleText = new TextView(context);
        titleText.setText("Termux AI Assistant");
        titleText.setTextColor(Color.WHITE);
        titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        titleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerLayout.addView(titleText);

        // Spacer
        View spacer = new View(context);
        headerLayout.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        // Close Button
        ImageButton closeBtn = new ImageButton(context);
        closeBtn.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        closeBtn.setImageTintList(ColorStateList.valueOf(Color.GRAY));
        closeBtn.setBackground(null);
        closeBtn.setOnClickListener(v -> dismiss());
        headerLayout.addView(closeBtn, new LinearLayout.LayoutParams(dpToPx(36), dpToPx(36)));

        mainLayout.addView(headerLayout);

        // Divider
        View divider = new View(context);
        divider.setBackgroundColor(Color.parseColor("#292929"));
        mainLayout.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));

        // --- MESSAGE HISTORY AREA ---
        mScrollView = new NestedScrollView(context);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        mScrollView.setLayoutParams(scrollParams);
        mScrollView.setFillViewport(true);

        mMessagesContainer = new LinearLayout(context);
        mMessagesContainer.setOrientation(LinearLayout.VERTICAL);
        mMessagesContainer.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));
        mScrollView.addView(mMessagesContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        mainLayout.addView(mScrollView);

        // Progress bar for loading state
        mProgressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        mProgressBar.setIndeterminate(true);
        mProgressBar.setVisibility(View.GONE);
        mProgressBar.setProgressTintList(ColorStateList.valueOf(Color.parseColor("#BB86FC")));
        mainLayout.addView(mProgressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(4)
        ));

        // Divider
        View divider2 = new View(context);
        divider2.setBackgroundColor(Color.parseColor("#292929"));
        mainLayout.addView(divider2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));

        // --- FOOTER INPUT ---
        LinearLayout footerLayout = new LinearLayout(context);
        footerLayout.setOrientation(LinearLayout.HORIZONTAL);
        footerLayout.setGravity(Gravity.CENTER_VERTICAL);
        footerLayout.setPadding(dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8));
        footerLayout.setBackgroundColor(Color.parseColor("#1A1A1A"));

        // EditText Input
        mInputEditText = new EditText(context);
        mInputEditText.setHint("Ask Termux AI...");
        mInputEditText.setHintTextColor(Color.parseColor("#757575"));
        mInputEditText.setTextColor(Color.WHITE);
        mInputEditText.setBackground(null);
        mInputEditText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        mInputEditText.setMaxLines(3);
        mInputEditText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inputParams.leftMargin = dpToPx(8);
        mInputEditText.setLayoutParams(inputParams);
        footerLayout.addView(mInputEditText);

        // Send Button
        mSendButton = new ImageButton(context);
        mSendButton.setImageResource(android.R.drawable.ic_menu_send);
        mSendButton.setImageTintList(ColorStateList.valueOf(Color.parseColor("#BB86FC")));
        mSendButton.setBackground(null);
        mSendButton.setOnClickListener(v -> sendMessage());
        footerLayout.addView(mSendButton, new LinearLayout.LayoutParams(dpToPx(48), dpToPx(48)));

        mainLayout.addView(footerLayout);

        return mainLayout;
    }

    private void sendMessage() {
        String query = mInputEditText.getText().toString().trim();
        if (TextUtils.isEmpty(query)) return;

        // Display user's message
        addMessageBubble("user", query);
        mInputEditText.setText("");

        // Store in local history
        mChatHistory.add(new ChatMessage("user", query));

        // Request loading state
        setLoading(true);

        // Call Gemini API in background thread
        mExecutor.execute(() -> {
            String aiResponse = callGeminiAPI();
            mMainHandler.post(() -> {
                setLoading(false);
                if (aiResponse != null) {
                    addMessageBubble("model", aiResponse);
                    mChatHistory.add(new ChatMessage("model", aiResponse));
                } else {
                    addMessageBubble("model", "Error: Failed to connect to Gemini API. Please make sure your API Key is configured correctly in AI Studio Secrets panel.");
                }
            });
        });
    }

    private void setLoading(boolean isLoading) {
        mProgressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        mSendButton.setEnabled(!isLoading);
        mInputEditText.setEnabled(!isLoading);
        if (isLoading) {
            mSendButton.setImageTintList(ColorStateList.valueOf(Color.GRAY));
        } else {
            mSendButton.setImageTintList(ColorStateList.valueOf(Color.parseColor("#BB86FC")));
        }
    }

    private String callGeminiAPI() {
        HttpURLConnection conn = null;
        try {
            // Get API key via BuildConfig (Securely configured by secrets-gradle-plugin)
            String apiKey = com.termux.BuildConfig.GEMINI_API_KEY;
            
            // Check if key is configured, if not, try to fallback gracefully or show warning
            if (TextUtils.isEmpty(apiKey) || "your_gemini_api_key_here".equals(apiKey)) {
                return "AI Assistant Key is not configured. Please enter your GEMINI_API_KEY into the Secrets panel in Google AI Studio to enable intelligence.";
            }

            URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=" + apiKey);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setConnectTimeout(60000); // 60 seconds timeout
            conn.setReadTimeout(60000);

            // Construct System Instruction to give role to the bot
            JSONObject sysInstruction = new JSONObject();
            JSONArray sysParts = new JSONArray();
            sysParts.put(new JSONObject().put("text", 
                    "You are Termux AI, an expert Linux and command-line assistant embedded inside Termux. " +
                    "Your job is to assist users in writing shell scripts, command execution, updating packages, " +
                    "and teaching them Linux utility tools. Keep responses highly compact, friendly, and practical. " +
                    "Ensure any terminal commands or scripts are explicitly wrapped in standard markdown code blocks using triple backticks " +
                    "(e.g., ```bash\\napt update\\n```) so that the user can easily copy or run them directly."));
            sysInstruction.put("parts", sysParts);

            // Construct contents (multi-turn conversation history)
            JSONArray contents = new JSONArray();
            for (ChatMessage msg : mChatHistory) {
                JSONObject contentObj = new JSONObject();
                contentObj.put("role", msg.role);
                JSONArray partsArray = new JSONArray();
                partsArray.put(new JSONObject().put("text", msg.text));
                contentObj.put("parts", partsArray);
                contents.put(contentObj);
            }

            JSONObject requestBody = new JSONObject();
            requestBody.put("contents", contents);
            requestBody.put("systemInstruction", sysInstruction);

            // Write output stream
            OutputStream os = conn.getOutputStream();
            os.write(requestBody.toString().getBytes("UTF-8"));
            os.close();

            // Read response
            int responseCode = conn.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    response.append(line);
                }
                br.close();

                // Parse AI response text from candidates
                JSONObject responseJson = new JSONObject(response.toString());
                JSONArray candidates = responseJson.getJSONArray("candidates");
                if (candidates.length() > 0) {
                    JSONObject content = candidates.getJSONObject(0).getJSONObject("content");
                    JSONArray parts = content.getJSONArray("parts");
                    if (parts.length() > 0) {
                        return parts.getJSONObject(0).getString("text");
                    }
                }
                return "Empty response received.";
            } else {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getErrorStream(), "UTF-8"));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    response.append(line);
                }
                br.close();
                return "Error Code: " + responseCode + "\nResponse: " + response.toString();
            }

        } catch (Exception e) {
            return "Exception: " + e.getMessage();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void addMessageBubble(String role, String text) {
        Context context = getContext();

        // Vertical wrapper layout for spacing
        LinearLayout msgRow = new LinearLayout(context);
        msgRow.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowParams.bottomMargin = dpToPx(16);
        msgRow.setLayoutParams(rowParams);

        // Align bubble based on sender
        boolean isUser = "user".equalsIgnoreCase(role);
        msgRow.setGravity(isUser ? Gravity.RIGHT : Gravity.LEFT);

        // Build the text segments (splitting out code blocks from regular text)
        List<TextSegment> segments = parseTextSegments(text);

        for (TextSegment segment : segments) {
            if (segment.isCode) {
                // Renders code block inside a beautiful dark card with Copy/Run buttons
                renderCodeBlock(msgRow, segment.content);
            } else {
                // Renders regular text bubble
                renderTextBubble(msgRow, segment.content, isUser);
            }
        }

        mMessagesContainer.addView(msgRow);

        // Auto-scroll to the bottom of the chat
        mScrollView.post(() -> mScrollView.fullScroll(View.FOCUS_DOWN));
    }

    private void renderTextBubble(LinearLayout parent, String content, boolean isUser) {
        if (TextUtils.isEmpty(content.trim())) return;

        Context context = getContext();
        TextView bubbleText = new TextView(context);
        bubbleText.setText(content);
        bubbleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        bubbleText.setTextIsSelectable(true);

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        // Make sure long paragraphs do not clip
        bubbleText.setMaxWidth((int) (getScreenWidthDp() * 0.75 * context.getResources().getDisplayMetrics().density));
        bubbleText.setLayoutParams(textParams);

        // Bubble rounded corners and margins
        GradientDrawable drawable = new GradientDrawable();
        int r = dpToPx(16);
        if (isUser) {
            bubbleText.setTextColor(Color.WHITE);
            drawable.setColor(Color.parseColor("#6200EE")); // Deep Indigo/Purple for user
            // Rounded corners: top-left, top-right, bottom-left, sharp bottom-right
            drawable.setCornerRadii(new float[]{r, r, r, r, r, r, 0, 0});
            bubbleText.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));
        } else {
            bubbleText.setTextColor(Color.parseColor("#E0E0E0"));
            drawable.setColor(Color.parseColor("#1F1F1F")); // Light Charcoal for AI
            // Rounded corners: top-left, top-right, sharp bottom-left, bottom-right
            drawable.setCornerRadii(new float[]{r, r, r, r, 0, 0, r, r});
            bubbleText.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));
        }

        bubbleText.setBackground(drawable);
        parent.addView(bubbleText);
    }

    private void renderCodeBlock(LinearLayout parent, String code) {
        final String cleanCode = code.trim();
        if (TextUtils.isEmpty(cleanCode)) return;

        Context context = getContext();

        // Main outer frame container
        LinearLayout codeFrame = new LinearLayout(context);
        codeFrame.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        frameParams.topMargin = dpToPx(6);
        frameParams.bottomMargin = dpToPx(6);
        codeFrame.setLayoutParams(frameParams);

        // Rounded Code Box background
        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setColor(Color.parseColor("#0F111A")); // Super Dark Monospace editor background
        frameBg.setCornerRadius(dpToPx(12));
        frameBg.setStroke(dpToPx(1), Color.parseColor("#292D3E"));
        codeFrame.setBackground(frameBg);

        // Header inside the code block (shows "bash / shell" title, and action icons)
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6));
        header.setBackgroundColor(Color.parseColor("#171A26"));
        
        // Header rounded corners (only top corners)
        GradientDrawable headerBg = new GradientDrawable();
        headerBg.setColor(Color.parseColor("#171A26"));
        headerBg.setCornerRadii(new float[]{dpToPx(11), dpToPx(11), dpToPx(11), dpToPx(11), 0, 0, 0, 0});
        header.setBackground(headerBg);

        TextView label = new TextView(context);
        label.setText("Bash Code");
        label.setTextColor(Color.parseColor("#80EE3C9E")); // Cool pink tint
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        label.setTypeface(Typeface.create("sans-serif-bold", Typeface.NORMAL));
        header.addView(label);

        // Spacer
        View space = new View(context);
        header.addView(space, new LinearLayout.LayoutParams(0, 1, 1f));

        codeFrame.addView(header);

        // Scrollable code container (horizontal scroll for long commands)
        HorizontalScrollView hsv = new HorizontalScrollView(context);
        hsv.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));

        TextView codeText = new TextView(context);
        codeText.setText(cleanCode);
        codeText.setTextColor(Color.parseColor("#A6ACCD")); // Elegant source code grey
        codeText.setTypeface(Typeface.MONOSPACE);
        codeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        codeText.setTextIsSelectable(true);
        hsv.addView(codeText);

        codeFrame.addView(hsv);

        // Bottom Action buttons (Copy / Run)
        LinearLayout actionButtonsLayout = new LinearLayout(context);
        actionButtonsLayout.setOrientation(LinearLayout.HORIZONTAL);
        actionButtonsLayout.setGravity(Gravity.RIGHT);
        actionButtonsLayout.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(6));

        // Copy button
        MaterialButton copyBtn = new MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle);
        copyBtn.setText("Copy");
        copyBtn.setTextColor(Color.parseColor("#82B1FF"));
        copyBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        copyBtn.setAllCaps(false);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Termux AI Command", cleanCode);
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
                Toast.makeText(context, "Command copied to clipboard", Toast.LENGTH_SHORT).show();
            }
        });
        actionButtonsLayout.addView(copyBtn);

        // Run button
        MaterialButton runBtn = new MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle);
        runBtn.setText("Run");
        runBtn.setTextColor(Color.parseColor("#80F529")); // Green Run button
        runBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        runBtn.setAllCaps(false);
        runBtn.setOnClickListener(v -> {
            TerminalSession session = mActivity.getCurrentSession();
            if (session != null && session.isRunning()) {
                // Paste directly and run in active terminal
                session.write(cleanCode + "\n");
                dismiss(); // Dismiss chat drawer so user can immediately see the code running!
            } else {
                Toast.makeText(context, "No active terminal session running.", Toast.LENGTH_SHORT).show();
            }
        });
        actionButtonsLayout.addView(runBtn);

        codeFrame.addView(actionButtonsLayout);
        parent.addView(codeFrame);
    }

    // --- Helper to parse markdown-like code blocks ---
    private static class TextSegment {
        final String content;
        final boolean isCode;

        TextSegment(String content, boolean isCode) {
            this.content = content;
            this.isCode = isCode;
        }
    }

    private List<TextSegment> parseTextSegments(String text) {
        List<TextSegment> segments = new ArrayList<>();
        if (text == null) return segments;

        String[] parts = text.split("```");
        for (int i = 0; i < parts.length; i++) {
            boolean isCodeBlock = (i % 2 != 0);
            String content = parts[i];
            if (isCodeBlock) {
                // Strip off optional language labels like "bash", "sh", or "shell" at the start of code block
                if (content.startsWith("bash\n")) {
                    content = content.substring(5);
                } else if (content.startsWith("sh\n")) {
                    content = content.substring(3);
                } else if (content.startsWith("shell\n")) {
                    content = content.substring(6);
                } else if (content.startsWith("linux\n")) {
                    content = content.substring(6);
                }
                segments.add(new TextSegment(content, true));
            } else {
                segments.add(new TextSegment(content, false));
            }
        }
        return segments;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getContext().getResources().getDisplayMetrics()
        );
    }

    private int getScreenWidthDp() {
        return getContext().getResources().getConfiguration().screenWidthDp;
    }
}
