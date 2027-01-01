# Allow special access for system-bar dimming

Darken can optionally extend its filter over system elements, bars and buttons. Normal dimming works without this service. Keep **Display over other apps** allowed as well.

## Android 13 demonstration

Start with [the Android 13 demonstration video and illustrated walkthrough](pixel-android-13.md).

This demonstration uses AOSP Android 13 (API 33) in an emulator with a Pixel 7 hardware profile. It is not a recording from a physical Pixel. Android 14, 15, 16 and manufacturer interfaces can differ. The guide illustrates the service itself and the additional restricted-settings step when Android requires it.

## Other manufacturers

The demonstration does not verify the Samsung, Xiaomi or OPPO procedure. For Samsung, look under **Settings → Accessibility → Installed apps**. Xiaomi documents **Downloaded apps** in its accessibility settings. Use the manufacturer instructions linked below if your menus differ. Device-specific recordings will be added after verification.

## What the optional service does

The service draws the filter. Darken does not request window-content reading, screenshots, gestures or key filtering. Android may still show a broad accessibility warning. Review that warning before deciding whether to enable the service.

Enabling the service does not start dimming by itself. Turn dimming on in Darken afterward. To disable the service, turn off **Dim system bars too** in Darken Settings. A separate accessibility shortcut or floating accessibility button is optional and is not required for the filter.

## If Android blocks the setting

On Android 13 and later, some installation methods require an additional **Allow restricted settings** step before enabling accessibility. If Android shows this restriction, follow the illustrated walkthrough. Only grant it to an app you trust.

If the option is missing, follow your phone’s own message. Its location and availability can depend on the Android version, installation method and device policy. A work or supervised device may prevent changes.

## Official references

- [Google — Learn about restricted settings](https://support.google.com/android/answer/12623953?hl=en)
- [Samsung — Advanced accessibility settings and apps](https://www.samsung.com/us/support/answer/ANS10001906/)
- [Xiaomi — Introduction to accessibility features](https://www.mi.com/global/support/faq/details/KA-728047/)

The guide opens on GitHub in your browser. Loading the page, images and video uses the browser’s Internet connection. The media is not bundled with Darken.
