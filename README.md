# LazyCleaner PRO 0.2.0

Native Android Kotlin phone cleaner.

- Screenshot and SHA-256 identical media review; bulk selection across pages, with one retained copy per duplicate group at scan time.
- Android MediaStore trash and permanent deletion, including sequential batches with system confirmation. Private Samsung Gallery/My Files trash may require the original app.
- Gmail OAuth consent and direct Gmail API review of spam and promotions; excludes marked important/starred, attachments and selected document/transaction keywords. User confirmation before moving messages to Gmail Trash. No permanent email deletion or server-side token storage.
- No automatic destructive background actions. Media access depends on Android permissions; screenshots recognized by filename and directory.

## Gmail setup (required before live authorization)
1. Enable Gmail API in a Google Cloud project.
2. Configure OAuth consent/branding and test users as required.
3. Create an Android OAuth client for package `com.lazycleaner.pro` with the SHA-1 fingerprint of the actual APK signing certificate. Use a consistent signing key across builds; never commit private keys.
4. Authorize from the app. Scope: `https://www.googleapis.com/auth/gmail.modify`. Production use may require Google verification.
5. The app uses Google's AuthorizationClient and calls Gmail over HTTPS. No OAuth passwords, access tokens or secrets are committed.

## Build
GitHub Actions > Build Android APK. Download the debug APK artifact only after a successful run. Phone testing and live Gmail authorization are still required.
