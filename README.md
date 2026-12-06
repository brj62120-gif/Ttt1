# My Gallery (Samsung Gallery-style, offline, no cloud sync)

## GitHub-এ APK বানানোর নিয়ম
1. নতুন একটা GitHub repo বানাও।
2. এই প্রজেক্টের সব ফাইল ঠিক এই ফোল্ডার স্ট্রাকচারে আপলোড করো (ZIP খুলে)।
3. `.github/workflows/build.yml` আছে, তাই push করলেই Actions চালু হবে।
4. Actions -> Build APK -> Artifacts থেকে `MyGallery-debug-apk` নামিয়ে APK ইনস্টল করো।
5. প্রথমবার খুললে photos/videos permission দিতে হবে।

## ফোল্ডার স্ট্রাকচার
```
settings.gradle.kts
build.gradle.kts
gradle.properties
.github/workflows/build.yml
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/res/values/themes.xml
app/src/main/res/values/colors.xml
app/src/main/res/drawable/ic_fg.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
app/src/main/java/com/mygallery/app/*.kt
```

## নতুন যোগ হয়েছে
- Create GIF (সিলেক্ট করে ⋮ > Create GIF) -> Pictures/GIFs
- Create collage (২-৬টা ছবি, layout/spacing/ratio/background) -> Pictures/Collages
- Editor-এ Stickers (emoji + shapes); crop/rotate/flip করলেও আঁকা/লেখা/স্টিকার থাকে
- Search: Shot types (Video, Motion photo, Selfie), People (Faces, Group photos), Expressions (Happy/Neutral/Sad)
  - মুখ চেনা ফোনের ভেতরেই হয় (ML Kit, offline)। প্রথমবার ব্যাকগ্রাউন্ডে ছবি স্ক্যান হয়।
- Suggested: একই দিনের ছবি থেকে Collage/GIF সাজেশন
- বাদ: Cloud sync, Shared ট্যাব, Samsung Themes/Wallpapers পেজ 
