# Run SwitchOS on your laptop

This gets the whole product running locally: the API, the web app and all 5 tracks of content. You don't need Docker, a database, or any payment or email accounts. The API starts its own throwaway PostgreSQL and prints sign-in codes to its console.

Tested on 26 Dec 2026 from a fresh clone on macOS (Apple silicon) with Temurin JDK 25, Maven 3.8.8 and Node 25.

## 1. Install the tools (one time)

| Tool | Version | Check with |
| --- | --- | --- |
| Git | any recent | `git --version` |
| Java JDK | **25** (Temurin recommended; 21 also works) | `java -version` |
| Maven | 3.8 or newer | `mvn -v` |
| Node.js | 20.9 or newer (22 LTS or later recommended) | `node -v` |

### macOS (Homebrew)

```bash
brew install git maven node
```

```bash
brew install --cask temurin@25
```

If that cask name isn't found, install JDK 25 from https://adoptium.net and pick "Temurin 25 (LTS)".

### Linux (Ubuntu or Debian)

```bash
sudo apt update && sudo apt install -y git maven curl
```

Install JDK 25 from https://adoptium.net (or `sdk install java 25-tem` with SDKMAN), and Node from https://nodejs.org or nvm. Then point the build at the JDK:

```bash
export SWITCHOS_JAVA_HOME=/path/to/jdk-25
```

### Windows

Use WSL2 with Ubuntu (`wsl --install` in an admin PowerShell, then restart), and follow the Linux steps inside Ubuntu. The build script is a bash script, so plain PowerShell won't run it.

## 2. Get the code

```bash
git clone git@github.com:pritam200/switch-os.git
```

```bash
cd switch-os
```

The repo has two folders, and the API expects them side by side exactly as cloned:

```
switch-os/
  switchos-app/       API (Spring Boot) and web (Next.js)
  switchos-content/   tracks, topics, resources, problems, quizzes (YAML)
```

## 3. Start the API (terminal 1)

```bash
cd switchos-app/api
```

```bash
./build.sh spring-boot:test-run -Dspring-boot.run.main-class=com.switchos.support.LocalDevApplication
```

The first run downloads dependencies from Maven Central and takes a few minutes. It's ready when you see both of these lines:

```
Started LocalDevApplication in ... seconds
Loaded dev content release 1 from .../switchos-content
```

The API is now on http://localhost:8080 and Swagger UI is at http://localhost:8080/swagger-ui.html.

Leave this terminal open. Sign-in codes appear here.

## 4. Start the web app (terminal 2)

```bash
cd switchos-app/web
```

```bash
npm install
```

```bash
npm run dev
```

Open http://localhost:3000.

## 5. Try it

1. Click **Start your 3-day free trial** and enter any email (it doesn't need to be real).
2. In terminal 1, find the line `DEV ONLY sign-in code 123456` and type that code.
3. Onboarding: pick a track, your hours per week and target date, and rate yourself. The plan preview updates as you go.
4. Build the plan. **Today** shows your tasks; finish one to get XP and start a streak.
5. Also try **Journey**, a topic page, a checkpoint quiz, **Skill report**, **Billing** (shows your 3-day trial) and **Settings** (export and delete your data).

## Good to know

- **Data resets on every API restart.** The local database is temporary, so you sign in and build a plan again each time. Content is reloaded from `switchos-content` on each start, so a YAML edit shows up after a restart.
- **Payments don't run locally** unless you add Razorpay test keys (see `switchos-app/README.md`, Configuration). Without them, subscribing shows "Payments are not switched on yet", and the trial still works.
- **Google sign-in doesn't work locally.** The "Continue with Google" button shows, but it needs Google OAuth keys. Use the email code.
- **Admin page:** a new account is a normal user, so the Admin link doesn't show.
- **Different ports:** if 8080 or 3000 is taken, add `-Dspring-boot.run.arguments=--server.port=8081` to the API command and start the web app with `SWITCHOS_API_ORIGIN=http://localhost:8081 npx next dev -p 3001`.

## Checks before you push

API tests (they start their own database):

```bash
cd switchos-app/api && ./build.sh test
```

Content validator (needs `0 errors`):

```bash
cd switchos-app/api && ./build.sh -q compile exec:java -Dexec.args="validate ../../switchos-content"
```

Web checks:

```bash
cd switchos-app/web && npm run typecheck && npm run lint && npm run build
```

## If something goes wrong

| Symptom | Fix |
| --- | --- |
| `JAVA_HOME` errors, or `release version 21 not supported` | You're on an old JDK. Install JDK 25. On Linux, set `SWITCHOS_JAVA_HOME` to its folder. |
| Maven can't download, `PKIX` or certificate errors | A company VPN or proxy is intercepting HTTPS. Disconnect from it on your personal laptop. |
| `Port 8080 already in use` | Another app is on that port. Stop it, or use the different-ports tip above. |
| Web page loads but every action fails | The API isn't running, or the web app is pointed at the wrong port (`SWITCHOS_API_ORIGIN`). |
| No sign-in code in terminal 1 | Search terminal 1 for `DEV ONLY`. Requesting a code more than 3 times in 15 minutes for the same email is blocked. |
| `Could not start embedded Postgres` | Rare. Check free disk space, and on Linux install `libxml2` and `libssl`. |
