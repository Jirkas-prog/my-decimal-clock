# My Decimal Clock

[**Download the universal APK**](https://github.com/Jirkas-prog/my-decimal-clock/releases/download/v1.1.0/My-Decimal-Clock-1.1.0-universal.apk) · [Release notes and checksum](https://github.com/Jirkas-prog/my-decimal-clock/releases/tag/v1.1.0) · [Jirka Store](https://github.com/Jirkas-prog/Jirkas-prog/blob/main/store.md)

What if the day had 10 or 100 hours? Compare either clock with your phone's local time. Each decimal hour has 10 minutes and each decimal minute has 10 seconds.

![Decimal and conventional clocks in landscape mode](docs/landscape.png)

## Choose the length of the day

Open **Settings → Hours per day** and select **100 h** or **10 h**. The app remembers your choice. Both the clock and the home screen widget switch together. The standard clock keeps ordinary time.

| Setting | Ticks per day | Length of one decimal hour | Length of one decimal second |
| --- | ---: | --- | --- |
| 100 h (default) | 10,000 | 14 min 24 s | 8.64 s |
| 10 h | 1,000 | 2 h 24 min | 86.4 s |

[See the 10-hour dial](docs/ten-hours.png) · [Find the setting](docs/settings.png)

[Single clock](docs/portrait.png) · [Portrait comparison](docs/compare-portrait.png) · [Digital view](docs/digital.png) · [Analog view](docs/analog.png)

## Using the clock

Choose English or Czech on first launch. Select Both, Digital or Analog, or swipe sideways to switch between views. Tap **Compare both clocks** to show local time alongside decimal time. In landscape the clocks sit side by side and the controls fade from view after a few seconds. Tap the clock to toggle the controls. Long-press it to see the conversion rules.

The short gold hand shows decimal hours, the white hand minutes and the turquoise hand seconds. On the 100-hour dial, read hours on the outer scale and minutes and seconds on the inner scale. On the 10-hour dial all three hands share a single 0–9 scale. The arc on the rim tracks the elapsed fraction of the day. The standard analog face uses 12 hours and its digital counterpart uses 24.

In Settings, try another time, switch the language or choose smooth or stepped seconds. Use **Keep screen on** to make a desk clock while the activity is visible. This setting is off by default. A time preview never changes your phone clock or home screen widget.

| Local time | 100 hours per day | 10 hours per day |
| --- | --- | --- |
| 00:00:00 | 00:0:0 | 0:0:0 |
| 06:00:00 | 25:0:0 | 2:5:0 |
| 12:00:00 | 50:0:0 | 5:0:0 |
| 18:00:00 | 75:0:0 | 7:5:0 |
| 23:59:59 | 99:9:9 | 9:9:9 |

The dial follows the device's local civil time. Time zone and daylight saving adjustments affect both clocks together. A skipped or repeated local hour is also skipped or repeated on the decimal dial.

## Home screen widget

1. Tap the widget icon beside the title. Choose **Add to home screen** and confirm with your launcher. If pinning is unavailable, long-press a blank part of the home screen and select **Widgets → My Decimal Clock**.
2. Tap the widget or open its settings in the app. Select **Enable live time**. Android uses a foreground service and offers an ongoing notification with a Stop action.
3. The clock aligns updates with the next decimal tick while the screen is on. The service pauses updates when the display goes dark and resynchronizes when it wakes. Android may delay or stop background work. If the device restarts or stops the service, re-enable live time in widget settings.

With live time off, the widget shows a timestamped reading. Use the refresh arrow to update it. Android's ordinary [periodic widget updates](https://developer.android.com/develop/ui/views/appwidgets/advanced#update-periodically) are limited to intervals of at least 30 minutes. Removing the last widget stops the service.

## Installation and privacy

Install the universal APK on Android 6.0 (API 23) or newer. It targets Android 16 (API 36). The APK contains no architecture-specific native libraries, ads, analytics or network permission. Android and device security settings control whether an APK from outside an app store can be installed. All preferences stay on the device.

## Artwork and screenshots

The launcher icon is drawn from the vector resources in this project. The screenshots show the running app on an Android emulator with the English interface. The Store preview is a JPEG export of the landscape screenshot.

## Building locally

The source has no third-party runtime dependencies. Set JAVA_HOME to a JDK 17 or 21 installation and ANDROID_SDK_ROOT to a local Android SDK containing platform 36 and build-tools 36.0.0. Run the following command using Python 3.9 or later.

```sh
python build.py
```

The script runs the pure Java clock tests, builds the APK, verifies its signatures and alignment, checks the manifest, and writes a SHA-256 checksum. On the first build it creates a private signing identity under `.signing/`. Back up this directory securely and never distribute it. To update an existing installation, use the same signing identity. Rebuilding the source archive on another machine creates a different identity unless you supply the original private signing files.

The included Gradle configuration is an alternative for Android Studio. Use the standalone script above to reproduce the tested build workflow.

## Verification

The arithmetic tests cover all 10,000 ticks on the 100-hour dial and all 1,000 ticks on the 10-hour dial, each standard second, midnight, fractional hand movement, multiple time zones and both Prague daylight saving transitions. Android UI checks used an isolated Android 14 emulator with Launcher3. Physical devices and third-party launchers have not been tested.
