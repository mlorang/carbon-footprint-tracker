# carbon-footprint-tracker
Carbon Footprint Tracker app for CISC 482

## Food scan demo

Open the project in Android Studio and run the `app` configuration with Android
SDK Platform 37 installed.

1. Tap **Scan food** on Home or **Scan** in the bottom bar.
2. Choose **Use default** for the prototype protein-bar photo, or **Open camera**
   and **Capture food** to take a photo.
3. Select **Add to report** from the review screen, then **View report**.
4. The Report tab lists today's confirmed food entries. Home and your sample
   leaderboard total include these entries. Backing out of a review adds nothing.

Entries are stored locally by calendar date and survive app restarts. Each review
can only be added once; use **Scan another item** for a separate entry. Photos are
not saved in the food log. Both photo paths use a **sample 0.7 kg CO₂e estimate**;
food recognition and actual emissions calculation are not implemented yet.
Home retains the prototype's 26 kg CO₂e sample baseline.

## Checks

```sh
./gradlew assembleDebug testDebugUnitTest assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest
```

The connected tests require a running emulator or Android device. They cover
confirmation, report navigation, activity recreation, cancellation, and duplicate
prevention in the local log.
