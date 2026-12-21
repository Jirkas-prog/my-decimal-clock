# My Decimal Clock

[**Download the universal APK**](https://github.com/Jirkas-prog/my-decimal-clock/releases/download/v1.2.0/My-Decimal-Clock-1.2.0-universal.apk) · [Release notes and checksum](https://github.com/Jirkas-prog/my-decimal-clock/releases/tag/v1.2.0) · [Jirka Store](https://github.com/Jirkas-prog/Jirkas-prog/blob/main/store.md)

What if the day had 10 or 100 hours? Compare either clock with your phone's local time. Each decimal hour has 10 minutes and each decimal minute has 10 seconds.

![Decimal and conventional clocks in landscape mode](docs/landscape.png)

## Choose the length of the day

Open **Settings → Hours per day** and select **100 h** or **10 h**. The app remembers your choice. The app and all home screen widgets switch together. The standard clock keeps ordinary time.

| Setting | Ticks per day | Length of one decimal hour | Length of one decimal second |
| --- | ---: | --- | --- |
| 100 h (default) | 10,000 | 14 min 24 s | 8.64 s |
| 10 h | 1,000 | 2 h 24 min | 86.4 s |

## Choose how far the hour hand travels

Open **Settings → One turn of the hour hand**. **Full day** makes one turn per day. **Half day** makes two turns per day, like the hour hand of a standard clock.

| Hours per day | Full day | Half day |
| --- | --- | --- |
| 100 | 100 hours per turn | 50 hours per turn |
| 10 | 10 hours per turn | 5 hours per turn |

On a half-day dial, the short hand points straight up at midnight and noon. After noon, add 50 or 5 to the hour on the dial. The digital readout and progress arc always span the whole day. Minutes and seconds keep their usual decimal scale.

[Settings](docs/settings.png) · [10-hour dial](docs/ten-hours.png) · [5-hour dial](docs/five-hours.png) · [50-hour dial](docs/half-day.png)

[Single clock](docs/portrait.png) · [Portrait comparison](docs/compare-portrait.png) · [Digital view](docs/digital.png) · [Analog view](docs/analog.png)

## Using the clock

Choose English or Czech on first launch. Select Both, Digital or Analog, or swipe sideways to switch between views. Tap **Compare both clocks** to show local time alongside decimal time. In landscape the clocks sit side by side and the controls fade from view after a few seconds. Tap the clock to toggle the controls. Long-press it to see the conversion rules.

The short gold hand shows decimal hours, the white hand minutes and the turquoise hand seconds. On the 100-, 50- and 5-hour dials, read hours on the outer scale and minutes and seconds on the inner scale. On the 10-hour dial all three hands share a single 0–9 scale. The arc on the rim tracks the elapsed fraction of the day. The standard analog face uses 12 hours and its digital counterpart uses 24.

In Settings, try another time, switch the language or choose smooth or stepped seconds. Use **Keep screen on** to make a desk clock while the activity is visible. This setting is off by default. A time preview never changes your phone clock or home screen widget.

| Local time | 100 hours per day | 10 hours per day |
| --- | --- | --- |
| 00:00:00 | 00:0:0 | 0:0:0 |
| 06:00:00 | 25:0:0 | 2:5:0 |
| 12:00:00 | 50:0:0 | 5:0:0 |
| 18:00:00 | 75:0:0 | 7:5:0 |
| 23:59:59 | 99:9:9 | 9:9:9 |

The dial follows the device's local civil time. Time zone and daylight saving adjustments affect both clocks together. A skipped or repeated local hour is also skipped or repeated on the decimal dial.

## Home screen widgets

Tap the widget icon beside the title and select a layout.

- **Decimal dial** shows a single three-hand clock with the full decimal time below it.
- **Two dials side by side** puts the decimal clock on the left and the standard clock on the right.
- **Digital clock** keeps the compact numeric display from the previous release.

<a href="docs/widget-picker.png"><img src="docs/widget-picker.png" width="270" alt="The three widget choices"></a> <a href="docs/widgets.png"><img src="docs/widgets.png" width="270" alt="The digital, single-dial and dual-dial widgets on the Android home screen"></a>

Confirm placement in your launcher. If direct pinning is unavailable, long-press a blank part of the home screen and open **Widgets → My Decimal Clock**. Long-press a widget to resize it on supported launchers.

Tap a newly placed widget or open **Home screen widgets** in the app and select **Enable live time**. Decimal displays advance every 8.64 or 86.4 seconds. The standard dial in the pair advances every second. Live mode uses one foreground service with an ongoing notification and a Stop action. It pauses when the display goes dark and resynchronizes when the screen wakes. Removing the last widget stops the service.

Without live time, widgets show a timestamped snapshot. Tap the refresh arrow for a new reading. Android may delay or stop background work. If the device restarts or stops the service, re-enable live time in widget settings.

## Installation and privacy

Install the universal APK on Android 6.0 (API 23) or newer. To upgrade from 1.1.0, open the new APK and choose **Update**. The update keeps your preferences and existing digital widgets. It targets Android 16 (API 36). The APK contains no architecture-specific native libraries, ads, analytics or network permission. Android and device security settings control whether an APK from outside an app store can be installed. All preferences stay on the device.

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

The arithmetic tests cover all 10,000 ticks on the 100-hour dial and all 1,000 ticks on the 10-hour dial, each standard second, noon and midnight, full-day and half-day hands, fractional hand movement, multiple time zones and both Prague daylight saving transitions. Android UI checks used an isolated Android 14 emulator with Launcher3. Physical devices and third-party launchers have not been tested.
