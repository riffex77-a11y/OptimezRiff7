# OptimezRiff Game Space — v6.0

## Visual refresh
- Charcoal dark surfaces, warm gray secondary text, subtle vertical gradients, and consistent rounded cards.
- Accent palette selector: red, blue, green, and purple. The selected accent is stored locally and used by the Game Space overlay.
- More consistent spacing and larger game-library tiles.
- Replaced the main app's emoji controls with compact text glyphs.

## Interaction and settings
- Added a dedicated Settings tab.
- Added a toggle for interface transition animations.
- Added short fade/slide transitions between tabs and retained button press feedback.

## Existing functionality retained
- Bottom-center Game Space handle and swipe-up panel.
- Draggable FPS HUD with saved position.
- Selected-game detection/launcher behavior and game overlay.
- Boost, screen recording, terminal tools, and Android gesture-navigation compatibility.

## Build
Open the `OptimezRiff` folder in Android Studio and build `app` > `assembleDebug`, or run:

```bash
gradle --no-daemon assembleDebug
```

The source package was updated, but an APK build was not run in this environment because Android SDK/Gradle are unavailable here. Verify the build in Android Studio before installing.
