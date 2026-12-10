BUZDAR ADMIN CONTROL — SEPARATE APP PACKAGE

This is a standalone administrator web app package. It is separate from the customer app and is intended to be deployed as its own Vercel project with its own URL.

WHAT IS INCLUDED
- index.html: Admin portal and dashboard
- manifest.webmanifest: Separate installable app identity
- sw.js: Dedicated service worker and cache namespace
- icons/: Admin app icons

IMPORTANT CONNECTION DETAILS
- Uses the existing Firebase project: buzdar-customer-service
- Preserves the existing Firebase configuration and authorized Admin UID in the app source.
- Admin email shown on the login screen: buzdarcomputersofficial@gmail.com
- Existing Firestore collections and Storage are shared with the customer app so existing customer records remain available.
- Payment receipts must still be manually verified by the administrator. Uploading a receipt alone does not mark payment as paid.
- Do not replace Firebase configuration, Admin UID, Firestore rules, or Storage rules with demo values.

DEPLOY AS A SEPARATE VERCEL PROJECT (ANDROID)
1. Create a NEW GitHub repository for the admin app, for example: buzdar-admin-app.
2. Extract this ZIP on your phone or computer.
3. Upload the FILES INSIDE the extracted folder to the new repository root. Do not upload the ZIP archive itself.
4. Commit the files to GitHub.
5. In Vercel, choose Add New Project and import the NEW admin repository.
6. Deploy with the default settings (Framework Preset: Other; Build Command: blank; Output Directory: blank or ./).
7. Vercel will assign a separate URL. You may change its project domain to a preferred name if available, e.g. buzdar-admin.vercel.app.
8. Open the new URL and sign in with the authorized administrator account.
9. On Android Chrome, use menu > Add to Home screen / Install app to install the separate Admin app.

SECURITY
This app checks the signed-in Firebase user's UID against the existing authorized Admin UID. Firestore and Storage security rules in the existing Firebase project must continue to enforce admin-only write permissions. Hosting the admin interface at a separate URL does not replace Firebase security rules.

NOTE
The ZIP is prepared from the latest customer-service project package and statically checked. It has not been deployed to Vercel or live-tested against Firebase from this environment.

DASHBOARD CARD NAVIGATION UPDATE
- Active Orders card opens the Orders tab and lists new/active product orders. Completed, cancelled and rejected orders are excluded from the active list.
- Repair Requests card opens the Repairing Requests tab and lists active repair requests. Completed and cancelled requests are excluded.
- Completed Jobs card opens History, showing completed product orders and repair jobs.
- The service-worker cache version is updated so the browser can load this newer build after deployment.


PWA INSTALLABILITY UPDATE (2026-12-10)
- Updated separate Buzdar Admin app icon in 192x192 and 512x512 PNG sizes.
- Updated manifest to use relative paths so it works when deployed at the repository root or a project subpath.
- Updated service worker cache version and resilient precaching; old Buzdar Admin caches are removed on activation.
- Added a standard PNG favicon reference and explicit service-worker scope.
- Keep this Admin app in its own GitHub repository and Vercel project.
- After deploying, open the site in Chrome, clear old site data if a previous failed install is cached, then use Install app / Add to Home screen.
