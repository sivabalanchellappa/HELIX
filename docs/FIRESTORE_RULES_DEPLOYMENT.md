# Deploying HELIX Firestore rules

The Library and Projects workspaces use the named Firestore database configured in `src/lib/firebase.js` and `firebase.json`.

A GitHub merge or Vercel frontend deployment does **not** publish Firestore security rules. If Library or Projects reports **Missing or insufficient permissions**, first verify that the rules from the repository's root `firestore.rules` file are deployed to Firebase project `gen-lang-client-0422625744`.

## Deploy

1. Install Node.js and npm.
2. Authenticate the Firebase CLI with an account that has permission to deploy Firestore rules:

   ```bash
   npx firebase-tools login
   ```

3. From the repository root, run:

   ```bash
   npm run deploy:firestore
   ```

4. Wait for Firebase CLI to confirm the deployment, then sign out and back into HELIX and test creating a project and saving an assistant answer.

## If permission errors continue

- Confirm the Firebase Console project is `gen-lang-client-0422625744`.
- Confirm the selected database is the named database configured in `src/lib/firebase.js`, not the default database.
- Check Firebase Console → Firestore Database → Rules and confirm the deployed rules match the repository's `firestore.rules`.
- Check the browser console for the exact denied path and operation. Do not make the rules public or use `allow read, write: if true` as a workaround.
