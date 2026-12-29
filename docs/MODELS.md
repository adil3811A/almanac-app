# The list of models

Readers choose from the models in one file: `shared/src/commonMain/composeResources/files/models.json`. To add, replace or remove a model, change only that file and build the app. No code changes.

| Line | What it is |
|---|---|
| `id` | A short name for the file on the phone: small letters, digits, `.`, `_` and `-`. **When the model file changes, give it a new id**, or phones that have the old one won't get the new one |
| `name` | What readers see. Keep it to one word if you can |
| `note` | One short line under the name |
| `url` | A direct https link to a `.litertlm` file. On Hugging Face, use the link with the version in it (`/resolve/<version>/`), not `/resolve/main/`, so the file can never change under you |
| `bytes` | The exact size of the file |
| `sha256` | Its checksum. The app refuses a file that doesn't match |
| `memoryGb` | The memory a phone should have. The app marks the most demanding model that fits as "best for yours" |

The order in the file is the order on the screen. One model works, and so do five.

**Size and checksum from Hugging Face:** open the file's page there; both are shown as "Size of remote file" and "SHA256". Or, for a file on your computer: `stat -c %s model.litertlm` and `sha256sum model.litertlm`.

**After a change**, run `./gradlew :shared:testAndroidHostTest`. A test reads the real file and says what is wrong with it.

**Test a new model for truth first.** Small ones invent things about real people. PLAN.md has the method and the results so far.

If you take a model off the list, readers who already have it keep it and can still remove it.
