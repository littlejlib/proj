# Icons and workspaces

## The icon object (proj.json and wsinfo.json)

`icon` is an object with any one or several of four sources. They are tried in this order, and anything else in the object is ignored:

```json
"icon": {
  "relpath": "../brand/logo.png",
  "gdriveid": "1AbC_dEf-GhI",
  "githubslug": "acme/billing",
  "url": "https://example.org/logo.png"
}
```

- `relpath`: a file, relative to the folder of the json file ITSELF. In `prp/proj.json` that is the `prp` folder, so `../brand/logo.png` reaches the project root; in `wsinfo.json` it is the workspace folder. Absolute paths are ignored.
- `gdriveid`: the id of an image on Google Drive. proj asks Google's public thumbnail address for it at 64 px, which only works for an image shared by link ("anyone with the link"). proj uses no account and no tool of its own for this.
- `githubslug`: `owner` or `owner/repo`. The avatar of the OWNER is used (`https://github.com/<owner>.png?size=64`; the size is added by the code, never stored). GitHub's made-up default avatar (a symmetric pattern of two flat colours) is not kept.
- `url`: an https address that is a DIRECT link to an image. It must answer HTTP 200, the first bytes must be an image (an HTML page is refused), and at most 4 MB.

With no network source, the avatar of the GitHub organisation of the folder's `origin` is used, again never the made-up one.

The result is ONE 64 px square PNG per project or workspace at `~/littlejlib/proj/icons/<uuid>.png`. Other apps read only that file. A failed fetch leaves `<uuid>.none` and nothing is asked again for a day.

The old string form (`"icon": "brand/logo.png"`: a path relative to the project root, or an https address) is still read for one release and always written as the object. `proj prp icons migrate [--apply] [dir...]` shows (dry run, the default) or rewrites every proj.json under the code bases whose icon is still a string.

Set it from the command line with `proj prp key --icon-relpath P --icon-github S --icon-gdrive ID --icon-url U` (`--icon-clear` removes it; `--icon <old string>` still works and is stored as the object), or in the project window.

## wsinfo.json

One per workspace folder (a base folder such as a code folder, a Drive folder, a home folder, a journal graph), at the ROOT of that folder.

```json
{ "uuid": "...", "name": "Code", "shortName": "code", "icon": { "relpath": "logo.png" }, "kind": "coding" }
```

`kind` is `coding`, `office` or `journal`; a journal also has `style`, `logseq` or `obsidian`.

- `proj workspace init <dir> --kind coding|office|journal [--style logseq|obsidian] [--name N] [--short S] [--icon-relpath P|--icon-github S|--icon-gdrive ID|--icon-url U]` creates or updates it and never changes an existing uuid.
- `proj workspace list [dir...]` every workspace known (code bases and plain groups of the settings, plus folders given): its kind, whether it has a wsinfo.json and an icon.
- `proj workspace show <dir>`
- `proj workspace icons refresh [--force]` re-resolves the icons of all projects and workspaces into the cache.
