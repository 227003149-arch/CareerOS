# Career coach · 0.6.0

## Start locally

1. Follow [the Windows setup](../README.md) for a private local database, process-scoped database password and frontend. Ordinary Spring Boot startup gives evidence, scoring, practice and planning without generated prose. Chat and résumé search require a dedicated pgvector-capable database. For that database set `$env:SPRING_PROFILES_ACTIVE='local,vector'` before launching. Keep the profile enabled after V6. The [new job recommendations](DISCOVERY.md) can also request a local explanation with this launcher. See [migration details](DATABASE.md).
2. For local AI advice, use `pwsh -NoProfile -File scripts/local-model.ps1` in place of the Maven start command from the project root. Keep the terminal open. Start the frontend separately with `npm run dev` in frontend. Use Ctrl+C to stop. This launcher requires the reviewed files below and a free loopback port 18091.
3. Sign in to a synthetic account. In **Settings → AI & local search**, allow local processing. Open [Career coach](http://127.0.0.1:5173/coach/REVIEW). Check the model status. Upload a selectable-text test PDF under **Résumés**. For chat about it, first index that version from **Local search**.
4. Reopen a report, plan, interview or thread from **Saved work**. A stale edit requires reopening the latest record. Use the trash button to delete individual records. Revoking local processing deletes all such history and indexes. Prior exports remain private files on disk.

## How the tools work

- **Résumé review** examines extracted text for known skills, common section labels, percentage evidence, short extraction and vague wording. The model summarizes the first 850 characters and suggests a clarity edit. Verify grammar and layout in the PDF. Headings and mentions can be ambiguous.
- **ATS estimate** uses only the supplied job text and selected résumé. Let S be the fraction of recognized job skills found in the résumé and K the fraction of job keywords found there. The estimate is round(100 × (0.7 × S + 0.3 × K)). When one denominator is zero the other gets full weight. If both are zero the user needs to add detail. Keywords are the first 30 distinct non-stop words with at least four characters and a letter. [Evidence.java](../backend/src/main/java/com/careeros/ai/Evidence.java) defines word boundaries, vocabulary, stop words and the requirement-language heuristic. Mentions can be optional or negated. This is an internal comparison with no guarantee of employer screening results.
- **Skill gaps** adds tracked skills and profile skill text to matching. It prioritizes missing terms marked by requirement language, estimates difficulty and offers learning links. Some links open a general training catalogue. Up to eight gaps can be carried into a plan. Match results depend on literal wording and the built-in vocabulary.
- **Mock interview** uses one to three prompts from one of eight tracks, tailored by role, subject and difficulty. The model adds an opening scenario and per-answer advice. Each score counts matched reference concepts using accepted synonyms plus difficulty-specific checks. The final score averages rounded percentages. Review answers against the explanations because keyword presence cannot establish technical correctness.
- **Roadmap** uses one to eight topics, experience, target role, goal, listed skills and one to forty hours per week. Each topic has exploration and application steps. Prior skills reduce exploration time. Weeks round up from total estimated hours. The model suggests a first project. Regeneration replaces that plan and resets progress after confirmation.
- **Career assistant** rebuilds up to eight recent records per category from skills, applications, goals, interviews and roadmaps for each question. Spring AI embeds short snapshots in a temporary pgvector table. A selected résumé adds its persistent version-specific passages. Cosine ranking and word overlap retain at most four citations. The previous question helps resolve follow-ups. A generated quote must occur in a cited excerpt. An unverified answer falls back to the closest passage. No hits return an explicit evidence gap. Search can miss synonyms. Historical turns retain their original excerpts. Start a new thread after twelve turns.

## HTTP contract

Use authenticated routes below `/api/v1/ai/coach`. Kinds are REVIEW, ATS, GAPS, PRACTICE, PLAN and CHAT. Detail responses include id, title, revision and a typed body. Keep the revision for edits. See [the request DTOs](../backend/src/main/java/com/careeros/ai/CoachController.java).

| Method and path | Inputs |
| --- | --- |
| GET /{kind}?page=0 | Eight most recent records per page |
| GET or DELETE /{kind}/{id} | Owner and kind must match |
| POST /analysis/{kind} | resumeId plus job for ATS or GAPS |
| POST /practice | role, subject, type, level, count |
| POST /practice/{id}/answer | revision, answer |
| POST /roadmaps | role, experience, goal, topics, weeklyHours and optionally replaceId with revision |
| PATCH /roadmaps/{id} | revision, zero-based step, completed |
| POST /chat | question and optionally resumeId for a new thread or threadId with revision for follow-up |

[Local limits](AI.md) apply to the account, including rule-based analyses. A chat with matches can consume two attempts, one for retrieval and one for advice. The launcher raises the model deadline to 60 seconds. The loopback request has a 55-second timeout and a 160-token generation cap. Keep prompts short. If the model fails, retry after checking the server and remaining allowance. No paid fallback is configured.

## Reviewed files and verification

The approved files are already in this workspace under ignored `.local/inference`. They are absent from a fresh Git checkout. The launcher performs no download. For a separately approved rebuild, obtain the following public artifacts anonymously, compare SHA-256 with `Get-FileHash` before use and keep the runtime libraries together.

- Save the [pinned Q4_K_M file](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf) as `qwen.gguf`. SHA-256 `6A1A2EB6D15622BF3C96857206351BA97E1AF16C30D7A74EE38970E434E9407E`. The [Qwen2.5-1.5B-Instruct model card](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF) identifies Apache 2.0.
- Extract `llama-b13435-bin-win-cpu-x64.zip` from [llama.cpp b13435](https://github.com/ggml-org/llama.cpp/releases/tag/b13435) into `runtime` with llama-server.exe directly inside. Archive SHA-256 `370cb8d2d0c1735a5fb83eec6d4a6916f39566b9fbb864baee9f0d409b47189c`. Keep third-party notices with the runtime. The launcher rechecks the executable and model at startup.

Use `pwsh -NoProfile -File scripts/local-model.ps1 -Verify` after [native smoke](../README.md). This starts offline CPU inference and runs the isolated pgvector suite with Docker Desktop, synthetic records and Edge. It does not need interactive database credentials. See backend/target/vector-browser.log and backend/target/vector-playwright for test results. The test profile permits twelve attempts per minute to exercise all six workflows in one browser session. The application default remains five.
