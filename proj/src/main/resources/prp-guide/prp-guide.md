# How to work with PRPs

A PRP (Project Requirement Prompt) is one requirement of a project: a file in the project's `prp/` folder that says what the user wants. `proj` keeps the PRPs, their history and the project's todo list. This text is the current convention; where an older text about PRPs differs (a "Usage Guide" block, `00-prp.index.md`, `/export`, a status markdown file), follow this one.

`<PRP>` below is the number of the PRP you work on: the first 4 symbols of its file name without the leading zeros. `prp/000400-export.md` is PRP 4, `prp/002H00-help.md` is PRP 2H. `<id>` is the number proj gave a todo (a todo is also called work item).

## Finding more by yourself

This page holds what you need on most days. Is what you need not here word for word, do not guess an option or a value: go down one level first. Reading help changes nothing.
- `proj prp --help` all commands, `proj prp plan --help` those of the todo list
- `proj prp <command> --help`, for example `proj prp plan set --help`: when to use it, examples, every option and every value it takes
- An error message names the command that puts it right.

## What to run, and when

You begin or go on with a PRP: read its file, then
- `proj prp recall <PRP>` prints where it stands, its open todos and what was said in the session before.

The user asks for something and you do not do it right now:
- `proj prp plan add "Sort the invoices by date" -p <PRP>` keeps it as a todo of your PRP. One command for each wish: three wishes, three commands. Then name the new ids in your answer to the user.
- This is the project's todo list. Keep no other list, in no file of your own.
- Out of another todo: add `--parent <id>`.
- `proj prp plan sent`: what your PRP gave away, in all projects. It stays yours: look at a result before you call it done.

You need something from the user, and they are not answering now:
- a question: `proj prp plan add "Keep the old log format?" -t discuss -p <PRP>`
- something they should try and confirm: `proj prp plan add "Try the new login" -t confirm -p <PRP>`
- Every new session in this project is told how many of these wait. A question written as a note is shown to nobody.

You work on a todo:
- begin: `proj prp plan set <id> -s doing`, before the work. If proj refuses because another session holds something it needs, stop and tell the user.
- finished: `proj prp plan set <id> -s done`. Stopped halfway: `-s open`. Not wanted any more: `-s dropped`.
- it must wait for other todos: `proj prp plan set <id> --after <other id>`, for one of another project `--after exporter#5`

Something happened that a later session must know: one line, at most 280 characters.
- `proj prp note <PRP> "Totals are rounded once, at the end" -k decision` the user decided or answered something
- `-k scope` the user made the PRP larger, smaller or different
- `-k built` you built it; `-k tested` you ran it for real and it worked; `-k confirmed` only after the user said it works
- `-k stalled` it cannot go on; `-k handover` what the next session must do first; no `-k` for anything else
- Details go into a file of the PRP (for PRP 4 `prp/000402-<what>.md`), named with `--ref`.

You want to see:
- what is open in this project: `proj prp plan list`; of one PRP: `proj prp plan list -p <PRP>`
- what waits for the user in all projects: `proj prp plan list --everywhere --for-me`
- one PRP in short: `proj prp status <PRP>`; all PRPs of this project: `proj prp list --open-only`
- a PRP made lately (today, this week), in any project: `proj prp find invoice export --rescan`
- an older PRP, in any project: `proj prp find invoice export`. This searches a stored list, and the state shown is the list's; `proj prp status` reads the PRP itself.

The work belongs to another project (a fault in its code, a feature it must get):
- `proj prp new "Parser fails on empty lines" --dir D:/work/exporter` makes a PRP there. You need no permission for that; it changes nothing in their code. `--dir` takes the folder of that project, not its name. Write into the new file: what happened with the exact error, how to repeat it, your workaround, and how one sees that it is fixed.

The user pauses, resumes or drops a PRP: `proj prp set-status <PRP> on_hold` (or `in_progress`, `cancelled`).

## Todo or PRP

A todo is one step or wish, kept with one command. A PRP is a requirement of its own that needs a page of text: a large new feature, or work in another project. When in doubt make a todo. A long instruction that touches several projects becomes one PRP per project: tell the user the split first. Each carries the context and the user's words unchanged in a fenced block.

## Another agent on a PRP

The user must have said yes to this PRP in this conversation: the agent works without asking for permission, in a tab nobody may be watching. A yes for one PRP is not a yes for the next.
- no yes yet: do not start it. Offer it to the user; `proj prp agent <PRP> --print` shows what would run and starts nothing.
- after the yes: `proj prp agent <PRP>`, and with a model the user named: `proj prp agent <PRP> --model sonnet`
- Settle open questions in the PRP first: the agent cannot ask you.
- "Tab opened" does not prove that it works; it may stand at a question such as "do you trust this folder?". Check a minute later with `proj prp recall <PRP> --list`: a line for its session means that it has begun, and the time in it is its last sign of life. No line: ask the user to look at the tab. `proj prp status <PRP>` proves nothing here, because proj itself writes the start note.

Long work that should survive this session goes to a PRP of its own; a short lookup to a sub-agent. Whoever works writes results to a file after every item.

## The end of your session

Save it while there is still room, without being asked: when about three quarters of your context, or of a limit the user named, is used. Both commands, every time; they can be repeated, and the newer copy replaces the older.
- `proj prp logs <PRP>` keeps the conversation
- `proj prp instructions <PRP>` copies the user's words from it into the PRP

If the PRP is not finished, also say what comes next: `proj prp note <PRP> "Next: the date filter" -k handover`

## Closing a PRP

A PRP is done when what it asks for is met and it had one real run where it is meant to run, by you or by the user, or the user says it is enough. Compiling and passing tests is not a real run. Then all three:
- `proj prp logs <PRP>`
- `proj prp instructions <PRP>`
- `proj prp note <PRP> "PDF export is in use" -k closed`

What is still open becomes a todo and does not hold the PRP open. Do not ask the user to test again what they have run.

## Rarer things, as examples

- `proj prp plan add "Repair the export" --tag critical --ref prp/000402-export.md -p <PRP>` how important it is (`--tag`, not `-t`), and a file with more
- `proj prp plan set <id> --uses test-account`, given to each of several todos: no two of them run at the same time
- `proj prp plan report --with billing,exporter --goal billing#31` what has to happen first to reach a todo
- `proj prp plan show <id> --history`, `proj prp status <PRP> --all` everything from the beginning
- `proj prp relate 9 supersedes 4` PRP 9 replaces PRP 4: the new one stands first. Other relations: parent, depends-on, blocks
- `proj prp resume <PRP> --fork` opens an old conversation again as a copy, when the user wants it
- `proj prp list --open-only --json` for a program; `proj prp find was:14` a number from before a renumbering

## The files

The files of PRP 4:
- `prp/000400-<name>.md` is the PRP itself. It is the user's text: only proj changes it (its head, and the user's words from `proj prp instructions`). Exception: a PRP you made yourself, until work on it starts. Never rename it; closing is a status.
- `prp/000401.status.jsonl` its notes: `proj prp note` writes, `proj prp status <PRP> --all` reads. An old `000401.status.md` is history.
- `prp/000401.meta.json` its one-line summary and relations: `proj prp summary`, `proj prp relate`
- `prp/000402-<what>.md`, `000403-...` your reports, drafts and data for it. Never put them in the project's root.
- `prp/workplan.jsonl` the todos; `index.jsonl` a cache; `proj.json` the project's short name. Never edit these by hand.
- Numbers use 0-9 and A-Z without I and O; `4`, `04` and `0004` are the same PRP. Across projects a PRP is `billing-4` and a todo `billing-4#31`: todo 31, inside PRP 4 (`billing#31` when it has no PRP). PRP numbers are base34, todo numbers ordinary decimal.
- Statuses of a PRP: new, in_progress, in_review (built, the user has yet to confirm), on_hold, blocked, closed, cancelled. proj sets most of them from your notes.
- A PRP file the user has open in notepadfx is changed only through notepadfx, never on disk.
- Keep private data out of PRP files, and `prp/` out of git.
