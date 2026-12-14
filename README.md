<div align="center">

<img src="docs/images/wavedrop_icon.jpg" alt="WaveDrop Icon" width="108" />

# WaveDrop

**হাই-স্পিড মোবাইল-টু-মোবাইল ভিডিও, অডিও, ছবি, অ্যাপ (APK) ও ফাইল শেয়ারিং অ্যাপ**  
*High-Speed Mobile-to-Mobile Video, Audio, Photo, App (APK) & File Sharing for Android*

[![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-00E5FF?style=for-the-badge&logo=android&logoColor=001F26)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-FF6B6B?style=for-the-badge&logo=kotlin&logoColor=white)](#)
[![UI](https://img.shields.io/badge/Design-Material%203-1CE8A7?style=for-the-badge)](#)
[![Languages](https://img.shields.io/badge/Language-%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE%20%7C%20English-1B2847?style=for-the-badge)](#)

<br />

<img src="docs/images/wavedrop_showcase_banner.jpg" alt="WaveDrop Media, Apps and Files Showcase" width="100%" />

</div>

---

## অ্যাপ পরিচিতি | Overview

**WaveDrop** হলো একটি আধুনিক Jetpack Compose ভিত্তিক অ্যান্ড্রয়েড শেয়ারিং অ্যাপ, যার মাধ্যমে কোনো ইন্টারনেট ডেটা খরচ না করেই একই Wi-Fi বা মোবাইল হটস্পটের মাধ্যমে এক মোবাইল থেকে অন্য মোবাইলে দ্রুত **ভিডিও, অডিও গান, ছবি, ইনস্টল করা মোবাইল অ্যাপ (APK) এবং যেকোনো ডকুমেন্ট বা ফাইল** পাঠানো ও গ্রহণ করা যায়।

অ্যাপ থেকে বের হয়ে গেলেও বা স্ক্রিন বন্ধ করলেও বিল্ট-ইন **Foreground Service** ও লাইভ নোটিফিকেশনের মাধ্যমে ফাইল শেয়ারিং ও ডাউনলোড নির্বিঘ্নে চলতে থাকে।

---

## প্রধান ফিচারসমূহ | Key Features

| ফিচার | বিবরণ |
| :--- | :--- |
| **ভিডিও ও অডিও শেয়ার** | জিরো-পারমিশন Android Photo Picker ও SAF দিয়ে একাধিক ভিডিও ও অডিও বাছাই করে তাৎক্ষণিক শেয়ার। |
| **ইনস্টল করা মোবাইল অ্যাপ (APK)** | ফোনে থাকা ইউজার ও সিস্টেম অ্যাপ খুঁজে (সার্চ ও আইকনসহ) সরাসরি `.apk` হিসেবে শেয়ার করার সুবিধা। |
| **ছবি ও যেকোনো ফাইল** | ছবি, PDF, ZIP, ডকুমেন্টসহ যেকোনো ধরনের ফাইল শেয়ার ও গ্রহণ করার ব্যবস্থা। |
| **লাইভ Wi-Fi শেয়ার + QR কোড** | বিল্ট-ইন HTTP/Socket সার্ভারের মাধ্যমে QR কোড, ৪ সংখ্যার পিন ও ডিরেক্ট ওয়েব লিংক—যেকোনো ব্রাউজার বা WaveDrop অ্যাপ দিয়েই ডাউনলোড করা যায়। |
| **স্বয়ংক্রিয় প্রেরক অনুসন্ধান (NSD)** | একই Wi-Fi বা হটস্পটে থাকা কাছাকাছি WaveDrop প্রেরক ফোন স্বয়ংক্রিয়ভাবে রাডারে খুঁজে পায়। |
| **ব্যাকগ্রাউন্ড সাপোর্ট** | অ্যাপ থেকে বের হয়ে গেলেও বা ব্যাক বাটন চাপলেও Foreground Service (`dataSync`) ও নোটিফিকেশনের মাধ্যমে কাজ চলতে থাকে। |
| **Quick Share / সিস্টেম শেয়ার** | এক ট্যাপে Android Quick Share, Bluetooth বা অন্যান্য অ্যাপের মাধ্যমে পাঠানোর সুবিধা। |
| **ইন-অ্যাপ মিডিয়া প্রিভিউ** | শেয়ারের আগে বা ডাউনলোডের পরেই অ্যাপের ভেতরেই ভিডিও, অডিও (ইকুয়ালাইজারসহ) ও ছবি প্রিভিউ করার প্লেয়ার। |
| **শেয়ার ইতিহাস ও দ্বিভাষিক UI** | Room ডাটাবেজে পাঠানো ও গৃহীত ফাইলের পূর্ণাঙ্গ ইতিহাস এবং এক ক্লিকে **বাংলা / English** ভাষা পরিবর্তন। |

---

## ভিজ্যুয়াল গ্যালারি | Visual Gallery

<div align="center">

### ওয়্যারলেস Wi-Fi ও QR ট্রান্সফার ফ্লো
<img src="docs/images/wavedrop_wifi_workflow.jpg" alt="WaveDrop Wireless QR and Wi-Fi Transfer Workflow" width="100%" />

<br /><br />

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/wavedrop_hero.jpg" alt="WaveDrop Hero Art" width="100%" />
      <br />
      <strong>হাই-স্পিড মিডিয়া ও অ্যাপ স্ট্রিম</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/wavedrop_radar.jpg" alt="WaveDrop Nearby Radar Art" width="100%" />
      <br />
      <strong>কাছাকাছি ডিভাইস রাডার স্ক্যানার</strong>
    </td>
  </tr>
</table>

</div>

---

## কীভাবে ব্যবহার করবেন | How It Works

### ১. ফাইল পাঠানোর নিয়ম (Send)
1. **পাঠান (Send)** ট্যাবে গিয়ে **ভিডিও**, **অডিও**, **ছবি**, **মোবাইল অ্যাপ** অথবা **অন্যান্য ফাইল** বাছাই করুন।
2. **Wi-Fi শেয়ার চালু** বাটনে ট্যাপ করুন—সাথে সাথে একটি **QR কোড**, **৪ সংখ্যার পিন** এবং **ডিরেক্ট লিংক** তৈরি হবে।
3. চাইলে **Quick Share / অ্যাপ** বাটনে ট্যাপ করে Android-এর নিজস্ব শেয়ার মেনু দিয়েও পাঠাতে পারবেন।

### ২. ফাইল গ্রহণের নিয়ম (Receive)
1. অপর মোবাইলে **গ্রহণ করুন (Receive)** ট্যাবে যান (দুটি ফোন একই Wi-Fi বা হটস্পটে যুক্ত থাকতে হবে)।
2. **কাছাকাছি প্রেরক** তালিকায় আসা ফোনের নামে ট্যাপ করুন, অথবা প্রেরকের ফোনে দেখানো IP ও পিন লিখে যুক্ত হোন।
3. পছন্দের ফাইলগুলো সিলেক্ট করে **সব ডাউনলোড করুন** চাপুন—ছবি গ্যালারিতে, ভিডিও `Movies/WaveDrop`-এ, অডিও `Music/WaveDrop`-এ এবং অ্যাপ/ডকুমেন্ট `Downloads/WaveDrop`-এ সেভ হবে।

---

## প্রযুক্তি ও আর্কিটেকচার | Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, Edge-to-Edge WindowInsets
- **Navigation & State:** Type-safe Navigation Compose (`@Serializable`), MVVM (`StateFlow`, `TransferEngine`)
- **P2P Networking:** Embedded `ServerSocket` HTTP/1.1 streaming server, `NsdManager` (`_wavedrop._tcp.`), ZXing QR generation
- **Background Execution:** `WaveDropForegroundService` (`dataSync`), WakeLock & WifiLock, live progress notification
- **Local Persistence:** Room Database (`TransferHistoryEntity`), Jetpack DataStore Preferences
- **Privacy & Play Policy:** Zero-permission Photo Picker (`PickMultipleVisualMedia`), Storage Access Framework (`OpenMultipleDocuments`), `<queries>` launcher visibility (no `READ_EXTERNAL_STORAGE`, no `QUERY_ALL_PACKAGES`)

---

## প্রজেক্ট স্ট্রাকচার | Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # Entry point & incoming SEND intent handler
├── data/
│   ├── MediaModels.kt                   # MediaItem, InstalledAppItem, ShareManifest
│   ├── AppDatabase.kt                   # Room database setup
│   ├── TransferHistoryDao.kt            # History queries
│   └── TransferRepository.kt            # Room + DataStore repository
├── media/
│   ├── MediaInspector.kt                # Video/Audio/Photo/File metadata & thumbnails
│   └── InstalledAppsLoader.kt           # Launcher app discovery & APK staging
├── transfer/
│   ├── TransferEngine.kt                # App-scoped background transfer coordinator
│   ├── WaveDropForegroundService.kt     # Persistent foreground service & notification
│   ├── LocalShareServer.kt              # HTTP/1.1 streaming server + NSD + Web Portal
│   ├── NsdDiscoveryManager.kt           # Local network peer discovery
│   ├── WifiTransferClient.kt            # Manifest fetcher & MediaStore downloader
│   ├── NetworkUtils.kt                  # Local IPv4 resolver & ZXing QR generator
│   └── SystemShareHelper.kt             # Android Quick Share / system chooser helper
└── ui/
    ├── MainScreen.kt                    # Adaptive NavigationBar / NavigationRail shell
    ├── MainViewModel.kt                 # UI state adapter
    ├── i18n/AppStrings.kt               # Bengali & English localization
    ├── theme/                           # Midnight acoustic Material 3 theme & custom fonts
    └── screens/                         # Send, Receive, History, QR Sheet, App Picker & Player
```

---

## বিল্ড ও রান | Build & Run

```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Run unit tests
./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest
```

---

## GitHub থেকে APK রিলিজ | GitHub APK Release

প্রজেক্টটি GitHub-এ পুশ করার পর স্বয়ংক্রিয়ভাবে `.apk` তৈরি ও **GitHub Releases**-এ প্রকাশ করার জন্য ওয়ার্কফ্লো (`.github/workflows/release-apk.yml`) যুক্ত করা হয়েছে:

1. **কোড পুশ করলেই স্বয়ংক্রিয় রিলিজ:**
   - `main` বা `master` ব্রাঞ্চে কোড পুশ করলে, অথবা `v*` ট্যাগ পুশ করলে স্বয়ংক্রিয়ভাবে APK বিল্ড হয়ে রিপোজিটরির ডানপাশের **Releases** সেকশনে সরাসরি ডাউনলোডযোগ্য `.apk` ফাইল যুক্ত হয়ে যাবে।
2. **এক ক্লিকে রিলিজ (Workflow Dispatch):**
   - আপনার GitHub রিপোজিটরির **Actions → Release WaveDrop APK → Run workflow** বাটনে ক্লিক করে ভার্সন ট্যাগ (যেমন `v1.0.0`) দিয়েও রিলিজ তৈরি করতে পারবেন।
3. **ট্যাগ পুশ করে কাস্টম ভার্সন রিলিজ:**
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
4. **নিজস্ব Release Keystore দিয়ে সাইন করতে চাইলে (ঐচ্ছিক):**
   - GitHub রিপোজিটরির **Settings → Secrets and variables → Actions**-এ নিচের তিনটি Secret যোগ করলে স্বয়ংক্রিয়ভাবে Release APK সাইন হবে:
     - `KEYSTORE_BASE64` (আপনার `.jks` ফাইলের Base64 স্ট্রিং, alias: `upload`)
     - `STORE_PASSWORD`
     - `KEY_PASSWORD`
   - এই Secret-গুলো না দিলেও ডিফল্টভাবে ইনস্টলযোগ্য `WaveDrop-vX.X.X.apk` সফলভাবে রিলিজ হবে।

> **টিপস:** আপনি চাইলে `docs/images/` ফোল্ডারে আপনার মোবাইলের আসল স্ক্রিনশট যোগ করে এই `README.md`-তে যুক্ত করতে পারেন।

