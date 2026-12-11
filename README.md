# carbon-footprint-tracker
Carbon Footprint Tracker app for CISC 482

## Food camera scanning (no LLM)

Camera scans use [LogMeal](https://docs.logmeal.com/docs/guides-getting-started-quickstart) for computer vision recognition from a JPEG and [Climatiq](https://www.climatiq.io/docs/api-reference/estimate) for carbon calculations from a selected emissions record and food weight. Only the basic Search and Estimate endpoints are used; no Mapping Agent or LLM is called.

### Configure a development build

1. Create a LogMeal account and get a **test APIUser token** (not an APICompany token).
2. Create a Climatiq account/API key with Search and Estimate access, including the food datasets you want to use. Some records need additional data licensing; a denied record produces an error rather than a fabricated footprint.
3. Add the following to the ignored `local.properties` **in this checkout**, keeping its existing `sdk.dir`:

   ```properties
   LOGMEAL_API_TOKEN=your_logmeal_apiuser_token
   CLIMATIQ_API_KEY=your_climatiq_key
   ```

4. Sync Gradle, rebuild, and run the `app` debug configuration with SDK Platform 37 installed. Keys are read at build time; changing them requires rebuilding.

These credentials are included in the debug APK. Use development/test credentials. Release builds deliberately contain no provider keys; a distributed production app should call an authenticated backend that holds provider credentials and issues per-user LogMeal access. No credentials are committed in this repository.

### Scan a food

1. Tap **Scan food** or **Scan**, then **Open camera** and allow camera access.
2. Frame one food and tap **Capture food**. The captured JPEG is uploaded to LogMeal. Photos are not persisted in the local food log.
3. Confirm the detected food. Recognition confidence is shown; discard and retake if the choices are incorrect. For plates with several foods, log each separately.
4. Choose a matching carbon record, checking preparation, region, year, description, and source. If needed, edit **Search carbon records** to use a simpler term. The app searches Climatiq data version 39 for weight-based Food Production records with `total` lifecycle coverage, avoiding partial transport/packaging estimates. A search result is never selected automatically.
5. Enter the food’s measured weight in grams (1–10,000), then **Calculate carbon footprint**. Climatiq receives the selected factor ID and grams converted to kg. A photo alone does not determine portion mass or exact ingredients.
6. Review the estimate and provider notices, then **Add to report**. The food name, weight, original kg CO₂e value, factor ID, source, region, year, description, lifecycle boundary, and notices are saved locally. Totals use the existing 0.1 kg precision; the individual API result displays three decimal places.

Loading, failed recognition, network failures, missing credentials, access denial, and rate limits cannot be saved as scan results. Search/estimate failures can be retried without taking another photo. Changing the food, search query, carbon record, or weight clears the previous estimate. Leaving review adds nothing. A configuration change discards the unsaved camera photo; retake it to resume.

**Use default** logs the pictured sample food and its demo estimate. The scan screen cycles through six foods as you reopen it or choose **Scan another item**. **Enter food manually** remains available without network or camera access, with demo values for protein bar (0.7), apple (0.1), and sandwich (1.2 kg per serving). Old saved scans retain their legacy sample values. Home retains its 26 kg sample baseline.

Entries survive app restarts. **Remove** and **Undo** preserve API scan details and totals. Manual entries retain their **Edit** action; scan entries are corrected by removing and rescanning.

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

API unit tests use fixture responses and a local HTTP server to check multipart uploads, authentication, parsing, gram conversion, exact factor selection, invalid responses, setup errors, and persistence precision without paid requests. The photo-review device tests cover saving only calculated results, weight invalidation, and scan storage with Remove/Undo. Live provider verification requires configured credentials and is separate from these checks.
