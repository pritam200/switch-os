# Run SwitchOS on your laptop

This gets the whole product running locally: the API, the web app and all 5 tracks of content. You don't need Docker or a database. The API starts its own throwaway PostgreSQL. All settings live in one config file; out of the box, sign-in codes print to the API console, and section 7 switches on real email, Google sign-in and payments.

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

## 3. Create your config file (one time)

Every backend setting lives in one file, `switchos-app/backend/config/local.yaml`. Git ignores it, so your keys never get committed. From the `switch-os` folder, start from the example:

```bash
cp switchos-app/backend/config/local.example.yaml switchos-app/backend/config/local.yaml
```

Then set `code-pepper` in it to a random value. You can generate one with:

```bash
openssl rand -hex 32
```

As copied, the file prints sign-in codes in the API console, with no email and no Google. Section 7 shows how to switch those on. Restart the API after any change to this file.

To keep the file somewhere else, set `SWITCHOS_CONFIG_FILE=/full/path/to/file.yaml` before starting the API.

## 4. Start the API (terminal 1)

```bash
cd switchos-app/backend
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

Accounts, answers, plans and progress are saved in `switchos-app/backend/.devdb`, so they are still there after you restart the API. To start again with an empty database, stop the API and delete that folder. Content you edit in `switchos-content` is loaded as a new release on the next start.

To look at the tables in a database app such as Postico, connect to host `localhost`, port `54329`, user `postgres`, no password, database `postgres`. The tables are in the `public` schema. The database only runs while the API is running.

## 5. Start the web app (terminal 2)

```bash
cd switchos-app/frontend
```

```bash
npm install
```

```bash
npm run dev
```

Open http://localhost:3000.

## 6. Try it

1. Click **Sign in** (top right) or **Start your 3-day free trial**. Both open the same page, `/sign-in`, for new and returning members. Enter any email (it doesn't need to be real while codes go to the console).
2. In terminal 1, find the line `DEV ONLY sign-in code 123456` and type that code. With email switched on (section 7), the code arrives by email instead.
3. Onboarding: pick a track, your hours per week and target date, and rate yourself. The plan preview updates as you go.
4. Build the plan. **Today** shows your tasks; finish one to get XP and start a streak.
5. Also try **Journey**, a topic page, a checkpoint quiz, **Skill report**, **Billing** (shows your 3-day trial) and **Settings** (export and delete your data).

## 7. Real email, Google sign-in and a public URL

### How members sign in

There is one sign-in page, `/sign-in`, linked from the top of the landing page. There are no passwords. A member types their email and gets a 6-digit code, or clicks **Continue with Google**. The account is the email address, so a member who paid signs in with the same email (or the Google account with that email) and lands on Today with their membership active.

### Send sign-in codes by email

In `config/local.yaml`:

1. Set `switchos.auth.code-sender: smtp`.
2. Set `switchos.mail.from` to the address emails come from.
3. Uncomment the `spring.mail` block and fill it in for your provider. The example file lists the settings for Gmail, Brevo, Amazon SES and Resend.

For quick testing, Gmail works: turn on 2-Step Verification for the Google account, create an App Password (Google Account > Security > App passwords), and use your Gmail address as both the username and `switchos.mail.from`. For launch, use a sending service on your own domain (Brevo, Amazon SES or Resend), so codes don't land in spam.

Restart the API, then sign in with your real email. If sending fails, the API console logs `SMTP delivery failed` with the reason, and the page says it couldn't send a code.

### Get a public https URL with ngrok

Google sign-in and Razorpay webhooks need an https address that Google and Razorpay can reach. ngrok gives your laptop one.

1. Install it (`brew install ngrok` on macOS, or see https://ngrok.com/download), create a free account and run the `ngrok config add-authtoken ...` command it shows you.
2. With both apps running, point ngrok at the **web app** (port 3000, not 8080). The web app forwards `/api/v1`, `/oauth2` and `/login/oauth2` to the API:

```bash
ngrok http 3000
```

3. Copy the `https://....ngrok-free.app` address it prints into `config/local.yaml`:

```yaml
switchos:
  web-base-url: https://abcd-1234.ngrok-free.app
```

4. Restart the API, then open the ngrok address in your browser instead of localhost.

The free plan gives you a new address each time ngrok starts, so update `web-base-url` (and the Google and Razorpay settings below) when it changes. A free static domain from the ngrok dashboard avoids this. On the free plan, visitors see an ngrok warning page once; click **Visit Site**.

Cloudflare Tunnel works the same way with no warning page: run `cloudflared tunnel --url http://localhost:3000` and use the `https://....trycloudflare.com` address it prints. The web app already accepts ngrok and Cloudflare tunnel addresses.

### Switch on Google sign-in

1. Go to Google Cloud Console > APIs & Services. Set up the **OAuth consent screen** (External, app name SwitchOS, your support email). While it's in Testing mode, add your own Google account under **Test users**.
2. Go to **Credentials > Create credentials > OAuth client ID** and choose **Web application**:
   - Authorized JavaScript origins: your `web-base-url`, for example `https://abcd-1234.ngrok-free.app`
   - Authorized redirect URIs: your `web-base-url` followed by `/login/oauth2/code/google`
   - You can add `http://localhost:3000` and `http://localhost:3000/login/oauth2/code/google` as well, for testing without ngrok.
3. Uncomment the `spring.security.oauth2` block in `config/local.yaml` and paste the client ID and client secret.
4. Restart the API. The **Continue with Google** button appears on the sign-in page.

The address in the browser, `web-base-url` and the Google redirect URI must all match exactly, or Google shows `redirect_uri_mismatch`.

### Test payments (optional)

1. In the Razorpay Dashboard, switch to **Test Mode** and create API keys and a ₹199 monthly plan.
2. Add a webhook with URL `<web-base-url>/api/v1/webhooks/razorpay`, a secret of your choosing, and the `subscription.*` events listed in the example config.
3. Put the keys, plan id and webhook secret in the `switchos.razorpay` block of `config/local.yaml` and restart the API.
4. Pay with one of Razorpay's published test cards or test UPI ids. Membership turns active only when the webhook arrives, which needs the ngrok address.

## Good to know

- **Data resets on every API restart.** The local database is temporary, so you sign in and build a plan again each time. Content is reloaded from `switchos-content` on each start, so a YAML edit shows up after a restart.
- **Payments are off** until you fill in the Razorpay block (section 7). Without it, subscribing shows "Payments are not switched on yet", and the trial still works.
- **The Google button is hidden** until the Google block in `config/local.yaml` is filled in (section 7).
- **Admin page:** a new account is a normal user, so the Admin link doesn't show.
- **Different ports:** if 8080 or 3000 is taken, add `-Dspring-boot.run.arguments=--server.port=8081` to the API command and start the web app with `SWITCHOS_API_ORIGIN=http://localhost:8081 npx next dev -p 3001`.

## Checks before you push

API tests (they start their own database):

```bash
cd switchos-app/backend && ./build.sh test
```

Content validator (needs `0 errors`):

```bash
cd switchos-app/backend && ./build.sh -q compile exec:java -Dexec.args="validate ../../switchos-content"
```

Web checks:

```bash
cd switchos-app/frontend && npm run typecheck && npm run lint && npm run build
```

## If something goes wrong

| Symptom | Fix |
| --- | --- |
| `JAVA_HOME` errors, or `release version 21 not supported` | You're on an old JDK. Install JDK 25. On Linux, set `SWITCHOS_JAVA_HOME` to its folder. |
| Maven can't download, `PKIX` or certificate errors | A company VPN or proxy is intercepting HTTPS. Disconnect from it on your personal laptop. |
| `Port 8080 already in use` | Another app is on that port. Stop it, or use the different-ports tip above. |
| Web page loads but every action fails | The API isn't running, or the web app is pointed at the wrong port (`SWITCHOS_API_ORIGIN`). |
| `redirect_uri_mismatch` from Google | The redirect URI in Google Cloud Console must be exactly `<web-base-url>/login/oauth2/code/google`, and you must open the site at that same address. |
| "We couldn't send a code" | Check terminal 1 for `SMTP delivery failed`. For Gmail, use an App Password, not your normal password. |
| No sign-in code in terminal 1 | Search terminal 1 for `DEV ONLY`. Requesting a code more than 3 times in 15 minutes for the same email is blocked. |
| `Could not start embedded Postgres` | Rare. Check free disk space, and on Linux install `libxml2` and `libssl`. |
