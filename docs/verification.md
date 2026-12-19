# Defense checks

Use two dedicated test accounts and a disposable playlist. Avoid clearing a real user's app data.

| Check | Expected result |
|---|---|
| Fresh install and launch | Authentication opens. Invalid input shows inline guidance. |
| Save, rename and delete a custom Vault item | Cancel preserves data. Confirm removes the item. Reopening the app preserves the result. |
| Create a music playlist and a video playlist | A song stays in Music and a video stays in Videos. Back with a draft asks whether to discard. |
| Share a playlist link | A recipient sees the playlist name and can cancel or import a copy. |
| Rotate while editing | The draft and current destination stay visible. |
| Deny alerts, then enable them in Settings | Downloads remain usable. With alerts enabled, completion produces a notification. |
| Airplane mode after download | A downloaded item plays. An uncached search gives recovery feedback. |
| Switch accounts A → B → A | B sees none of A’s library, settings or active playback. A retains its own changes. |
| Sign into A on a clean device | Cloud metadata returns. Downloaded files need to be downloaded again. |
| Firestore rules simulator | For each of vault_items, library and preferences, owner reads and writes succeed. Signed-out and different-UID requests fail. |

## Independent usability test

Hand the phone to a friend. Ask them to find a song, make a playlist, share it and find a downloaded item. Do not point to controls. Record the first place they hesitate, what they expect and whether they can recover. Repeat after any adjustment.

### Local release verification

The defense-v1.0.1 build passed nine JVM tests. On the Pixel 10 emulator, AccountIsolationTest wrote playlists with the same ID under two different local owners and verified the records after reopening both databases. The test uses synthetic owner IDs. It does not exercise Firebase login or the deployed rules.

The emulator reported Firestore PERMISSION_DENIED during verification. Until service access is restored, demonstrate the local library and avoid relying on a cloud restore. Check that the intended Firebase project has a default Firestore database, service access and owner-only rules matching the repository.
