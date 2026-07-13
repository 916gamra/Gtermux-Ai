<div align="center">
  <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/8/82/Termux_logo.svg/512px-Termux_logo.svg.png" width="120" alt="Termux Logo"/>
  <h1>GTermux Pro AI</h1>
  <p><b>The Ultimate AI-Powered Terminal Environment for Android</b></p>
  
  [![Android](https://img.shields.io/badge/OS-Android-3DDC84?style=flat-square&logo=android)](#)
  [![Kotlin](https://img.shields.io/badge/Language-Java/Kotlin-0095D5?style=flat-square&logo=kotlin)](#)
  [![AI](https://img.shields.io/badge/AI-Gemini_2.0-8E75B2?style=flat-square&logo=googlegemini)](#)
</div>

---

## 🚀 Overview

**GTermux Pro AI** is an advanced, developer-focused fork of the legendary Termux terminal emulator. It seamlessly integrates a powerful, context-aware Artificial Intelligence assistant directly into your command-line workflow. 

Say goodbye to switching apps to search for bash syntax, debug compilation errors, or write complex scripts. GTermux AI sees what you see and helps you fix it instantly.

## ✨ Key Features

### 🧠 1. Context-Aware AI Assistant
The AI doesn't just answer generic questions; it **reads your terminal**.
- Extracts up to the last 2500 characters of your active terminal session.
- Automatically understands compilation errors, stack traces, and system states without you needing to copy-paste.

### ⚡ 2. Direct Code Execution
When the AI generates a command, script, or code snippet, you don't need to copy it.
- **One-Click Run:** Click the `▶ Run` button on any AI-generated code block to instantly pipe it into your active Termux session and execute it.

### 🌊 3. Real-Time Streaming (SSE)
Powered by the Gemini API, the assistant streams responses in real-time.
- Fast, fluid, and non-blocking asynchronous UI.
- Native rendering of Markdown, bold text, and syntax-highlighted code blocks.

### 🎨 4. Pro Dark UI
A custom-built, modern Android View interface designed specifically for developers.
- Pure Java/Android programmatic layout (No XML overhead).
- Ergonomic dark mode (`#0a0a0f`) to reduce eye strain during late-night coding sessions.

---

## 🛠️ Architecture & Core Components

For developers looking to contribute or understand the AI integration, the magic happens primarily in these files:

*   **`AIAssistantActivity.java`**: The heart of the AI.
    *   Handles the UI rendering dynamically.
    *   Manages the SSE (Server-Sent Events) connection to Google's Gemini API.
    *   Parses Markdown and injects interactive `Run` buttons.
*   **`TermuxActivity.java`**: The main terminal interface.
    *   Hooks into the AI via intent triggers.
    *   Exposes `getCurrentSession().getEmulator().getScreen().getTranscriptText()` to feed terminal context to the AI.
*   **Integration Flow**:
    1. User hits the AI button in the terminal.
    2. `AIAssistantActivity` launches, grabbing terminal context in the background.
    3. User asks a question -> Context + Question sent to Gemini.
    4. AI streams back -> User clicks `Run` -> Code is sent back to `TermuxActivity` via `session.write()`.

---

## ⚙️ Setup & Configuration

To use the AI features, you need a free Gemini API key from Google AI Studio.

1. Open GTermux Pro and launch the AI Assistant.
2. Click the **⚙️ Settings** icon in the top right corner.
3. Enter your **Gemini API Key**.
4. (Optional) Customize the **System Prompt** to change the AI's personality (e.g., "Act as a senior DevOps engineer").
5. (Optional) Change the target model (Default: `gemini-2.0-flash-exp`).

---

## 🚧 Development Roadmap & Contribution Guidelines

We welcome pull requests! Here are some areas where you can help improve GTermux Pro AI:

### 1. Multi-Turn Memory Management
- **Current State:** Stores history in a static `ArrayList` during the app's lifecycle.
- **Goal:** Implement persistent storage (SQLite/Room or JSON file) so chat history survives app restarts.

### 2. Syntax Highlighting Engine
- **Current State:** Basic regex-based Markdown parsing.
- **Goal:** Integrate a robust native syntax highlighter (like `Highlight.js` via WebView or a native library like `Prism4j`) for better language-specific code coloring.

### 3. Agentic Capabilities
- **Current State:** AI suggests code, user clicks run.
- **Goal:** Allow the AI to run commands autonomously (with a confirmation prompt), read the output, and self-correct errors in a loop.

### 4. Customizable Themes
- **Goal:** Allow users to switch between predefined developer themes (Dracula, Monokai, Solarized) for the AI chat interface.

### Building from Source
1. Clone the repository: `git clone https://github.com/yourusername/GTermux-Pro-AI.git`
2. Open the project in **Android Studio**.
3. Sync Gradle and build the APK.
4. Ensure you have the NDK installed for compiling the native terminal bootstrap libraries.

---

## 🛡️ Privacy & Security Note

- **Context Sharing:** Terminal context is *only* sent to the API when you explicitly send a message to the AI. It does not stream your terminal continuously.
- **API Keys:** Your API keys are stored locally and securely in Android's `SharedPreferences`.

---
<p align="center">Built with ❤️ for Hackers, Makers, and Developers.</p>
