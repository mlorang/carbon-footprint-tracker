# Carbon Lens

*Tracking your carbon footprint for a better tomorrow, today.*

Carbon Lens is a CISC 482 Android prototype by Saaketh, Brendon, Michael, and Ammar. It helps students see how day-to-day choices, such as commuting to campus and choosing lunch, contribute to their estimated footprint. The app brings together a daily report, a weekly goal, food and trip logging, and a sample friends leaderboard.

## Run the app

1. Clone this repository and open its root folder in Android Studio.
2. In **SDK Manager**, install **Android SDK Platform 37**. Use Android Studio's embedded JDK for Gradle sync.
3. In **Device Manager**, create or start a phone emulator, or connect an Android device with USB debugging enabled. The app supports Android 7.0 (API 24) and newer.
4. Select the `app` run configuration and your device, then click **Run**. The launcher lists the app as **Carbon Tracker**.

The three walkthroughs use built-in sample data. **Demo scan** works without a camera or camera permission. **Open camera** uses CameraX and needs camera access and an available rear camera. [Android Studio build and run guide](https://developer.android.com/studio/run).

## Walk through the prototype

### 1. Review your footprint and set a weekly goal

1. On **Home**, note today's estimate, then tap **Report**. The **Daily summary** breaks the total down by car, public transit, and food.
2. Tap **View weekly trend** → **Set goal**. Enter `100` kg CO₂e and tap **Save goal**. If a goal already exists, tap **Edit goal**. The weekly view shows how much of the goal you've used.
3. Tap **Explore detailed reports** to see the time-of-day breakdown and suggestions such as taking the bus or choosing a plant-based meal.

### 2. Compare with friends and open a friend's report

1. Tap **Ranks** in the bottom bar. The leaderboard shows your position, the gap to the next friend, and the full list. The lowest estimated footprint ranks first.
2. Tap **Jeff M.** directly on the leaderboard. His sample report shows a total and a breakdown by source.
3. Switch between **Day**, **Week**, and **Month**, then tap **Back to rankings**.

### 3. Review a demo scan and log a meal

1. On **Home**, tap **Scan food**, or select **Scan** in the bottom bar. On a fresh run, **Demo scan** starts with the sample protein bar.
2. On **Scan report**, tap **Change food** and select **Lentil bowl**. Check the sample estimate of **0.4 kg CO₂e**.
3. Tap **Add to report**. On the **Entry added** screen, tap **View report** and confirm that the lentil bowl appears in **Today's food report**.
4. Return to **Report** to see the effect on the daily estimate. With a fresh 26 kg CO₂e baseline and no other entries, the total becomes **26.4 kg CO₂e**. Home and your sample rank use the updated total.

You can also choose **Enter food manually**, select a sample food, enter 1–9 whole servings, and tap **Review food** to check the estimate before saving. Saved entries can be removed from the report, and **Undo** restores the most recent eligible removal. Use **Edit** on entries that support it to change the food or serving count.

## Prototype data and design

The 26 kg CO₂e baseline, demo food values, and friends' footprints are sample data. The app uses preset estimates for camera captures and demo foods. Photo capture does not perform automatic food recognition, and captured photos are not saved in the food log. Confirmed food entries and weekly goals are stored locally.

The team explored recent trips, weekly trends, and friends in early sketches and storyboards. In paper testing, three of four participants preferred the camera-first design, and feedback supported keeping detailed reports and access to a friend's footprint. The mid-fidelity Figma prototype combined those ideas. Design critique led to clearer report breakdowns and an explicit food-save confirmation with a shortcut to the saved entry.

## References and assets

- **Android libraries** — The app uses Kotlin, Jetpack Compose with Material 3, and CameraX. Versions are recorded in the [Gradle version catalog](gradle/libs.versions.toml). [Jetpack Compose documentation](https://developer.android.com/compose) · [CameraX documentation](https://developer.android.com/media/camera/camerax).
- **Design and sample data** — Report baselines come from the team's Figma report design and are defined in [ReportScreen.kt](app/src/main/java/com/example/carbontracker/ReportScreen.kt). Demo food estimates are defined in [FoodLogStore.kt](app/src/main/java/com/example/carbontracker/FoodLogStore.kt).
- **Demo food images** — The assets are in [drawable-nodpi](app/src/main/res/drawable-nodpi). The default protein-bar photo came from the team's Figma prototype. The repository history records the other images as showcase assets without individual creator or license information.
- **Competitive research** — The project compared a lifestyle quiz, spending-based estimates, and personalized climate actions. [Global Footprint Network Footprint Calculator](https://www.footprintcalculator.org/) · [Commons](https://www.thecommons.earth/faq) · [Earth Hero](https://www.earthhero.org/app/).

## Build and test

From the repository root, run the Gradle wrapper. On Windows PowerShell, use `.\gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug testDebugUnitTest assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest
```

Unit tests cover report calculations, weekly goals, suggestions, leaderboard ranking, incentives, and food entries. Connected tests require a running emulator or device and exercise the food review, save, report navigation, and edit flows.
