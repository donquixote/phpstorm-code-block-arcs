# Writing style for the spec

This guide applies to the files in `spec/` and to `AGENTS.md`. It does not cover the texts that users of the plugin
see, such as the settings page and the change notes.

Write for a reader who knows programming but has not followed the project. That reader may be a person or an AI agent
that starts without any memory of earlier sessions. Both should be able to act on a file without guessing.

## Sentences

Write full sentences. Use the imperative for instructions, for example "Keep the case arcs clear of the code."

Put one rule or fact in each sentence. When two facts are connected, name the connection with a word such as
"because", "so", "unless" or "only if". Do not leave it to a semicolon, a colon or an arrow.

Use parentheses only for a short addition, such as the name of a constant. Never nest them. If the content of a
parenthesis is a rule or an exception, give it its own sentence.

## Context

Begin each file with what the feature is and what the user of the plugin sees. Show a small code example if the rules
are hard to picture.

Explain a project term where the file first uses it, even if another file explains it too. If a full explanation would
be too long, give a short one and link to the other file. Avoid nicknames that are never explained.

Describe things in this order: what the user sees, why it is that way, and where it is in the code. Keep code names out
of the rules where possible, so that the rules can be read without them.

## What belongs here

Explain what is specific to this project. Do not explain general programming knowledge, and do not retell what the code
does step by step.

Each kind of information has one place, so that copies cannot contradict each other:

- **Spec**: what the user sees, the reasons, user decisions and rejected ideas. Add one small example for a rule that is
  hard to picture. End with a short section that names the classes and methods to start reading, and the tests.
- **Tests**: edge cases, combinations and exact expected results. Put them into the code sample, the assertions and the
  name of the test. Use a comment only to say why a case matters.
- **Javadoc**: how a method works, geometry and constants.

Use the same word for the same thing everywhere. Prefer the word that the code uses, so that a search finds both.

## Layout

Keep paragraphs short, about two to four sentences, and give each one a single topic. Add a heading when the topic
changes, so that a reader can find a rule without reading the whole file.

Use a list for items of the same kind, such as the values of a setting. Use paragraphs for explanations. Do not turn an
explanation into a list of fragments.

## Decisions

Write "(user decision)" after a rule that the project owner decided. Ask before changing such a rule.

Give the reason for a rule if it is known. If it is not known, do not invent one.

Name rejected ideas in a short section at the end of the topic, so that nobody suggests them again by accident. Each
one needs enough words to be recognized. The full story belongs in `<topic>.history.md`.

## Example

Too compressed:

> **States**: the group's state; in the caret's group with several label lines per label; match: the arm's.

Better:

> The turn into a case has the state of its case group. There is one exception: in the group that contains the caret,
> each line with case labels has its own state. In a `match`, the turn has the state of its arm.
