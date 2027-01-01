# Android 13 demonstration — special access

**Demonstration only.** Recorded with Darken 1.3.8 on AOSP Android 13 (API 33), using a Pixel 7 emulator profile. This is an emulator recording. Physical Pixels, newer Android releases and manufacturer interfaces can differ.

## Video

[Watch or download the demonstration (MP4)](media/android-13-special-access.mp4).

The video is silent, with English captions. You can pause on any screen. GitHub may offer a download instead of inline playback; open the MP4 in your browser or video player.

[![Allow restricted settings — video preview](media/pixel13-09-allow-restricted.png)](media/android-13-special-access.mp4)

## Before you start

Keep **Display over other apps** allowed for Darken. Accessibility is optional and extends the filter to system bars. Enabling the service itself does not turn dimming on.

## 1. Open the optional service

In Darken, open **Manage permissions → Accessibility**. Read the explanation, then tap **Open accessibility settings**. Select **Darken** under **Downloaded apps**.

<img src="media/pixel13-01-permissions.png" alt="Darken permissions menu with optional Accessibility entry" width="360">

If Android lets you enable the service immediately, skip to step 3. If it displays **Restricted setting**, continue below.

<img src="media/pixel13-04-restricted.png" alt="Android 13 restricted-setting message" width="360">

## 2. Allow the restricted setting

Open the main Android **Settings → Apps → See all apps → Darken**. Open the **three-dot menu → Allow restricted settings** and confirm any system request.

**If the menu is missing**, open App info through the Android Settings app list. During this demonstration, App info opened directly from Darken did not show the three-dot menu. Your installation method or device policy may also affect availability.

<img src="media/pixel13-08-app-info.png" alt="Darken App info opened from Android Settings, with three-dot menu at the top right" width="360">

<img src="media/pixel13-09-allow-restricted.png" alt="Three-dot menu showing Allow restricted settings" width="360">

## 3. Enable Use Darken

Return to **Accessibility → Downloaded apps → Darken**. Turn on **Use Darken**. Review Android’s warning and choose **Allow** if you agree. The **Darken shortcut** switch can stay off.

<img src="media/pixel13-12-enable-service.png" alt="Use Darken service switch, separate from the optional Darken shortcut" width="360">

<img src="media/pixel13-13-confirm-service.png" alt="Android accessibility confirmation warning" width="360">

Android displays a broad accessibility warning. Darken’s service only draws the filter and does not request window-content reading, screenshots, gestures or key filtering.

## 4. Return to Darken

Turn dimming on normally. To disable the accessibility service later, switch off **Dim system bars too** in Darken Settings. The standard overlay remains available while its permission is granted.

<img src="media/pixel13-14-service-enabled.png" alt="Use Darken enabled while Darken shortcut remains off" width="360">

## Reference

[Google’s current explanation of restricted settings](https://support.google.com/android/answer/12623953?hl=en) covers Android 13 and later. Follow the wording shown on your own phone if it differs from this demonstration.
