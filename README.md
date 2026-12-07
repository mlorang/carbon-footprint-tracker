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

You can also choose **Enter food manually**, select a sample protein bar, apple,
or sandwich, and enter 1–9 whole servings. **Review food** shows the food,
servings, and sample estimate before you confirm it. Invalid serving counts cannot
be reviewed. Manual entry is available without camera permission.

Entries are stored locally by calendar date and survive app restarts. Each review
can only be added once; use **Scan another item** for a separate entry. Photos are
not saved in the food log. Both photo paths use a **sample 0.7 kg CO₂e estimate**.
Manual foods use demo estimates per serving (protein bar: 0.7, apple: 0.1,
sandwich: 1.2 kg CO₂e). These are placeholder values, not verified emissions data.
Food recognition and actual emissions calculation are not implemented yet.
Home retains the prototype's 26 kg CO₂e sample baseline.

To correct a mistake, tap **Remove** on that entry in Report. The entry is removed
from the saved daily log, and totals in Report, Home, and the sample leaderboard
update immediately. **Undo** restores the most recently removed entry to its
original position, including after switching tabs or restarting the app that day.
Removing another entry replaces the previous Undo option. Yesterday's entries
cannot be restored into today's report.

Manual entries also have an **Edit** action in Report. Change the selected food or
serving count, then tap **Save changes** to update the existing entry and totals.
**Cancel** or Android Back discards the draft. Edits preserve the entry's position
and do not create a second entry. Photo entries keep their sample scan estimate
and do not have an Edit action.

## Leaderboard

Open **Ranks** in the bottom bar, or **View full leaderboard** on Home, to see your
rank, the gap to the next friend, and the full list. The lowest footprint ranks
first, and equal footprints share a rank. Home shows five rows and always includes
yours. Friends and their footprints are sample data.

## Checks

```sh
./gradlew assembleDebug testDebugUnitTest assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest
```

The connected tests require a running emulator or Android device. They cover
confirmation, report navigation, activity recreation, cancellation, and duplicate
prevention in the local log, manual food entry, serving validation, and loading
older saved photo entries. Unit tests check totals for mixed foods and servings.
Connected tests also cover removal, Undo, same-named entries, recreation, and
keeping Undo within the original calendar date.
They also cover editing, draft recreation, cancellation, updated totals, and
preventing edits from recreating removed or previous-day entries.
