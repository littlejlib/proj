<!-- Written by `proj claude install`. `proj claude install --undo` removes it, `proj claude status` says whether it is current. -->
# proj: PRPs and the todo list of a project

A PRP (Project Requirement Prompt) is a requirement document in a project's `prp/` folder. `proj` (on PATH) manages PRPs and the project's todo list.

- Before you read, make, continue or close a PRP: run `proj prp guide` once in this session and do what it says. It names the right command for each situation and replaces any older PRP instructions.
- The user wants something in a project with a `prp/` folder and you do not do it right now: keep it with `proj prp plan add "<what>" -p <PRP number>`. Keep no todo list of your own.
- Start another agent with `proj prp agent` only after the user said yes to that PRP in this conversation: it works without permission prompts. Without a yes, `--print` shows the command and starts nothing.
- What else there is: `proj prp --help`.
