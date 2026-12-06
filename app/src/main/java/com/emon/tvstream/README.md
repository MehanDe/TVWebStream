# TV Stream (Fire TV / Android TV)

A simple full-screen WebView browser made for Android TV and Fire TV.

It lets you open websites you choose, with a stronger ad/tracker blocker and remote-friendly controls (D-pad + Menu button).

---

## Important Disclaimer

**This application does not host, store, upload, or distribute any movies, TV shows, anime, or other copyrighted content.**

- The app is only a WebView wrapper (a simple browser).
- All websites and content you open are provided by third-party websites that **you** choose to visit.
- The developer of this app does **not** own, control, or take responsibility for any content on those websites.
- This app does **not** encourage or promote copyright infringement.
- You are solely responsible for making sure that any website you visit and any content you watch complies with the laws of your country.
- Use this app only for legal purposes and only with websites you are allowed to access.

By using this app you agree that:

- You will not use it to access or distribute copyrighted material without permission.
- The developer is not responsible for any misuse of the app or for any content loaded through it.
- The developer is not affiliated with any of the websites you may open.

This project is provided for personal and educational use only.

---

## Features

- Full-screen WebView optimized for TV
- Stronger ad and tracker blocking
- “My Sites” home screen – save your favorite websites
- Remote control support (D-pad + Menu button)
- Improved tile navigation (highlight jumps between clickable elements on the page)
- Simple menu for reload, clear cache, toggle adblock, etc.
- Hardware acceleration and performance tweaks

---

## Requirements

- Android TV, Google TV, or Amazon Fire TV
- Android 5.1 (API 22) or higher
- Internet connection

---

## How to Install

### Option A – Build with GitHub Actions (recommended)

1. Push the code to your GitHub repository.
2. Go to the **Actions** tab.
3. Wait for the workflow to finish.
4. Download the generated `TVStream.apk` from the artifacts.
5. Install the APK on your TV (sideload).

### Option B – Build locally

1. Open the project in Android Studio.
2. Build → Build Bundle(s) / APK(s) → Build APK(s).
3. Copy the APK to your TV and install it.

---

## How to Use the App

### First launch

1. Open the app.
2. You will be asked to add at least one website.
3. Enter a name (example: “My Site”) and the full URL (example: `https://example.com`).
4. Press Save.

The app will then open that website in full screen.

### My Sites (Home screen)

- Press the **Back** button while watching to return to the home screen.
- Use the D-pad to move between the site tiles.
- Press **OK / Center** to open a site.
- Long-press a tile if you want to edit or delete it.
- Use the “+ Add Site” tile to add more websites.

### Menu (Remote)

Press the **Menu** button on your remote to open the menu.

Available options:

- **My Sites** – go back to the home screen
- **Add Site** – add a new website
- **Reload Page** – refresh the current page
- **Adblock ON / OFF** – turn the ad/tracker blocker on or off
- **Clear Cache** – clear WebView cache and history
- **Exit** – close the app

### Tile Navigation (on websites)

When you are browsing a website:

- Use the **D-pad** to move the yellow highlight between buttons and links.
- Press **OK / Center** to click the highlighted element.
- The highlight automatically hides after a few seconds of inactivity.
- Press any direction again to bring the highlight back.

This makes it much easier to use websites with a TV remote.

### Media keys

- **Play / Pause** button on the remote can play or pause a video when one is present on the page.

---

## Adblocker

The app blocks a large list of common advertising and tracking domains, plus some common ad-related URL paths.

- You can turn the adblocker on or off from the Menu.
- The blocker is not perfect. Some ads may still appear depending on the website.
- Blocking trackers and ads can make many sites load faster and cleaner.

---

## Notes & Limitations

- This is a WebView. Playback quality and features depend entirely on the website you open.
- Some websites may not work well with a TV remote or may require a mouse cursor mode.
- Fullscreen video is supported when the website itself supports it.
- The app does not download videos. It only displays the pages you open.
- Always respect the terms of service of any website you visit.

---

## Privacy

- The app does not collect personal data.
- No accounts are required.
- No analytics or tracking are built into the app itself.
- Websites you visit may still collect data according to their own privacy policies.

---

## Legal Notice

This application is provided “as is”, without warranty of any kind.

The developer:

- Does not host or distribute any copyrighted media
- Does not claim ownership of any content loaded through the app
- Is not responsible for third-party websites or their content
- Encourages users to support content creators through legal means

If you do not agree with these terms, do not use the app.

---

## Credits

- Built as a personal WebView wrapper for Android TV / Fire TV
- Adblocking is done locally inside the app by intercepting requests
- Tile navigation inspired by common TV browser patterns

---

## License

Use this project at your own risk for personal purposes only.
