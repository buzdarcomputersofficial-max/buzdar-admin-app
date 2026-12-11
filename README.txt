BUZDAR ADMIN — PWA INSTALL FIX PACKAGE

IMPORTANT: This package must be deployed at the ROOT of the existing buzdar-admin-app Vercel project.

Upload/replace these root entries in the existing GitHub repository:
- index.html
- manifest.webmanifest
- sw.js
- vercel.json
- favicon.png
- icons/ (folder)

Do not upload the ZIP itself and do not put these files inside an extra folder.
Keep existing Firebase project configuration and authorized admin UID in index.html unchanged.

After commit, wait for the Vercel deployment to show Ready. Then verify these URLs return successfully:
- https://buzdar-admin-app.vercel.app/manifest.webmanifest (JSON manifest)
- https://buzdar-admin-app.vercel.app/sw.js (JavaScript)
- https://buzdar-admin-app.vercel.app/icons/admin-icon-192.png (PNG)
- https://buzdar-admin-app.vercel.app/icons/admin-icon-512.png (PNG)

Only after these endpoints work should Chrome installation be tested. Existing installed/cached versions may need site data/service worker refresh.

This package has been statically validated locally; it has not been deployed or live-tested from this environment.

PUBG UC PRICES: Open Admin Dashboard > UC Prices. Set PKR prices and availability for 30, 60, 325, 660, 1,800, 3,850 and 8,100 UC. The customer app reads these documents from Firestore pubgPackages. Keep the same Firebase project and authorized Admin UID.
