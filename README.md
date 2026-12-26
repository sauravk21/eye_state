# Eye State for Android

Choose a still photo to see **Open**, **Closed**, or **Unknown** for each eye. The app runs MediaPipe Face Landmarker locally and measures eye aspect ratio (EAR) for up to eight faces. Left and right refer to the subject.

## Run

Open this folder in Android Studio and run the app on an ARM device with Android 7.0 (API 24) or newer. To build with Android SDK 35 and JDK 17 or 21, use the Gradle wrapper.

```sh
./gradlew :app:assembleDebug
```

The 64-bit ARM APK is in `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`.

## Integrate into another Android app

1. Copy [EyeStateDetector.java](app/src/main/java/com/example/eyestate/EyeStateDetector.java) and [face_landmarker.task](app/src/main/assets/face_landmarker.task) to the matching source and assets directories in your app.
2. Enable Java 17 compile options, set the minimum SDK to 24 or newer, and include `google()` among your dependency repositories. Add these settings to the app module.
3. Pass a correctly oriented bitmap. The sample’s [PhotoLoader](app/src/main/java/com/example/eyestate/PhotoLoader.java) handles gallery image orientation. Run detection on a background thread, reuse the detector for a batch, and close it on that thread.

```kotlin
dependencies {
    implementation("com.google.mediapipe:tasks-vision:0.10.26.1")
}
android {
    androidResources.noCompress += "task"
}
```

```kotlin
// Inside a worker thread with a Context and a Bitmap.
EyeStateDetector(context).use { detector ->
    for (face in detector.detect(bitmap)) {
        Log.i("Eyes", "Left ${face.left().state()} (EAR ${face.left().ear()})")
        Log.i("Eyes", "Right ${face.right().state()} (EAR ${face.right().ear()})")
    }
}
```

## Interpreting EAR

For each eye, the detector divides the average of two upper-to-lower lid distances by the corner-to-corner distance. It measures distances in image pixels so portrait and landscape images use the same geometry. Rotating a fixed set of landmarks in the image plane preserves these distances. Model predictions can still vary with pose.

An EAR at or below 0.20 gives **Closed**. At or above 0.23 it gives **Open**. Intermediate values, out-of-frame eye points, and eye widths under eight pixels give **Unknown**. These are starting thresholds. Validate them on representative photos, especially for squinting, partially hidden eyes, or strong head turns. A single still image measures eye state at that moment.

The app bundles Google’s [Face Landmarker FP16 model](https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task). [Android Face Landmarker guide](https://ai.google.dev/edge/mediapipe/solutions/vision/face_landmarker/android)
