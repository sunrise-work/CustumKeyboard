# Private-Keyboard (Android)

![Platform](https://shields.io)
![Language](https://shields.io)
![UI](https://shields.io)
![Network](https://shields.io)

A privacy-first, full offline Android custom keyboard built with Kotlin and Jetpack Compose. Does not require the internet, local storage only, and rich customization.



Security and Privacy Architecture

- No internet access: The system architecture precludes the transmission of any data—such as keystrokes, clipboard history, or personal dictionaries—outside the device.
- Fully local processing: Text prediction, gesture-based input recognition (work in progress), self-learning user dictionaries, and neural machine translation—all these processes take place exclusively on the device itself.
- Isolation of local data: User-specific text snippets (email addresses, passwords, templates), clipboard history, and custom background images are stored strictly within the application’s isolated environment.




Key Features

Intelligent Input and On-Device AI:
- Swipe/Glide Typing: Smooth trajectory visualization with path-to-word matching for both Russian and English dictionaries.
- Self-Learning T9 and Smart Auto-Correction: Learns user-specific slang and terminology locally through repeated use; supports one-tap undo via the Backspace key (to suppress unwanted corrections) and allows users to blacklist specific words by long-pressing a suggestion.
- Offline Real-Time Translator: Powered by an integrated Google ML Kit (supporting Russian ↔ English only), it replaces text in real-time directly within the active chat field.



 Tools
 
- Compact text editor: Features quick cursor navigation (`← ↑ ↓ →`, start/end of line), a selection mode toggle, and "Select All," "Copy," "Cut," and "Paste" buttons positioned directly above the keys (can be toggled on/off via the pencil icon).
- Local clipboard manager: Automatically tracks your clipboard history, allowing you to paste or clear items with a single tap (includes support for saving/pinning favorite items).
- Custom snippets/triggers: Define short triggers (e.g., `@@` for an email address or custom key sequences) in the settings to instantly expand them via the suggestion bar.
- Emoji panel: 500+ emojis with contextual suggestions: A comprehensive, categorized emoji keyboard that tracks your recently used emojis and provides automatic emoji suggestions as you type.

 Extensive Interface Customization
- Theme Builder: A wide range of built-in presets (Light, Dark, AMOLED, Material You, Nord, Dracula, Yandex, etc.), plus a full-featured color palette editor (for backgrounds, keys, function buttons, text, and accent colors).
- Custom Backgrounds: The ability to set any image from your gallery as a background, with adjustable dimming (0% to 90%) and key transparency (25% to 100%).
- Gestures: Access symbols via long-press or swipe (Gboard-style layout), trigger functions with an upward swipe, add an optional top row for numbers, adjust keyboard height and margins, and fine-tune haptic feedback (vibration response).



Technology Stack

- Language: Kotlin
- UI: Jetpack Compose within an InputMethodService
- Offline translation: Google ML Kit Translate (com.google.mlkit:translate)
- CI/CD: Automated build of debug APK files using GitHub Actions



 Installation

1. Go to the [Releases](../../releases) section (or select the latest successful build under the Actions tab).
2. Download and install the APK file on your Android device.
3. Open "System Settings" → "System" → "Languages ​​& input" → "On-screen keyboard" and enable "Private Keyboard".
