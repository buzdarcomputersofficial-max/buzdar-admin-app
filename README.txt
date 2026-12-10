BUZDAR ADMIN CONTROL — PWA INSTALLATION FIX PACKAGE

This package keeps the existing standalone Admin app and its clickable dashboard cards, while strengthening the install metadata and service worker files for Android Chrome.

PRESERVED
- Existing Firebase project configuration: buzdar-customer-service
- Existing authorized Admin UID in index.html
- Existing dashboard, customer/order/repair/payment/PUBG functionality and clickable dashboard cards
- Existing separate Admin app identity and dark navy / blue theme

PWA CHANGES
- Explicit manifest identity, relative start URL and scope
- Separate 192x192 and 512x512 regular and maskable icon declarations
- Apple touch icon and 32x32 favicon
- Updated service worker with app-shell precache, navigation fallback and old Buzdar Admin cache cleanup
- Cache version bumped to force the new service worker build after deployment

DEPLOY ONCE (IMPORTANT)
1. Extract this ZIP.
2. Open the extracted folder named Buzdar-Admin-PWA-Final.
3. Select ALL files and folders INSIDE it: index.html, manifest.webmanifest, sw.js, README.txt and icons folder.
4. Upload those files to the ROOT of the existing GitHub repository: buzdar-admin-app. Do not upload the ZIP itself and do not create an extra nested folder.
5. Replace the existing files when GitHub asks. Keep the repository name and existing Vercel project connection unchanged.
6. Commit the update using the commit message supplied in ChatGPT.
7. Wait for the existing Vercel project deployment to finish successfully.
8. Then open https://buzdar-admin-app.vercel.app/ in Chrome, not an in-app browser. If the old site was already open, close it and reopen the site after deployment. Chrome may take a short time to refresh the service worker and installability status.

INSTALL
Chrome menu (three dots) > Install app. If Chrome shows Add to Home screen instead, choose that option.

IMPORTANT LIMITATION
This ZIP is statically validated, but it cannot activate itself on the live website. The GitHub files must be deployed by the existing Vercel project first. Live installability cannot be confirmed until that deployment is complete and Chrome checks the deployed site.
