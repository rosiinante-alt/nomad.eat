# Account and Backup Decision

## Recommendation: no Google Sign-In in the hackathon MVP

Nomad.eat should work immediately, without an account, and remain useful in
airplane mode. For the Android demo and first store release, keep menus,
preferences, photos, and order history local on the device.

Google Sign-In would introduce OAuth consent, Firebase Authentication setup,
new privacy disclosures, account deletion requirements, offline token states,
and cloud backup conflict handling. None of those are required for the
hybrid-AI judging criteria. A local product is a stronger fit for the app's
offline promise.

## Ship now

- Room for decoded menus and order history.
- DataStore for settings.
- Export menus and settings as a local JSON file.
- Delete all local data from Settings.
- Explain: “Your menus stay on this phone unless you explicitly use cloud AI
  fallback. Nomad.eat has no account.”

## Optional post-hackathon backup

Add an explicitly optional **Back up across devices** feature later. Keep it
out of onboarding and out of the critical scan/order path:

1. Settings → Backup & sync → Sign in with Google.
2. Explain before consent that decoded menu text, preferences, and timestamps
   will be uploaded. Make photo backup separately opt-in.
3. Use Firebase Authentication with Google provider.
4. Store records under UID-scoped Firestore paths with strict security rules.
5. Provide Sync now, Pause sync, Download my data, Delete cloud data, and Sign
   out controls.
6. Continue local use while signed out/offline; queue uploads when connected.

Suggested later data model:

```text
users/{uid}/menus/{menuId}
  menuLanguage, restaurantContext, dishesJson, decodedBy,
  createdAt, updatedAt, photoStoragePath?
```

Use stable IDs and `updatedAt` for an initial last-write-wins policy. Do not
silently merge two edited records; show a conflict sheet instead.

When this is added, update the privacy policy and Play Data Safety form for
account data, cloud-stored menus, deletion behavior, and Firebase services.
Provide both in-app account deletion and a reachable web deletion route if
required by the store policy. Keep “Continue without account” permanently.

**Decision:** now = no account, local Room/DataStore, export/delete controls;
later = optional Google-backed sync after the Android demo is stable.
