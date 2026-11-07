# Publish ShareFlow to GitHub

Complete the Windows build and run the phone checklist before sharing a public repository. Read the attribution and license, then check the staged files for private data. Android Studio settings, `local.properties`, build output, and signing keys are excluded by `.gitignore`. Use example links and notes in public screenshots.

## Prepare the local commit

Install [Git for Windows](https://gitforwindows.org/) if needed. From the extracted ShareFlow project root in PowerShell, run the commands below. Use your own Git identity if Git asks for one. If this is already a Git repository, skip initialization.

```powershell
git init -b main
git add .
git add --chmod=+x gradlew
git diff --cached --check
git diff --cached --stat
git status
git commit -m "Build the ShareFlow Android MVP"
```

Check that `gradle/wrapper/gradle-wrapper.jar`, `app/schemas/`, tests, and `.github/workflows/android.yml` are present in the commit.

## Create and push when you are ready

1. Sign in to GitHub. Under your own account or the intended organization, create an empty repository named `ShareFlow`. Choose **Public** for a public portfolio or **Private** to keep it restricted. Leave the initial README, license, and gitignore options unchecked because your commit contains these files.
2. Copy the HTTPS remote URL from GitHub. Replace `YOUR-USER` below with the account or organization that owns the repository. Git for Windows may open a browser to sign you in.
3. After the push, open the repository’s **Actions** tab and check the **Android build** workflow. Complete the physical-device checklist separately. [GitHub’s import guide](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github)

```powershell
git remote add origin https://github.com/YOUR-USER/ShareFlow.git
git remote -v
git push -u origin main
```

A source repository is enough for the MVP portfolio. If you add a GitHub Release, tag the verified commit as `v0.1.0`, describe the supported Android versions, and identify any attached APK as a debug build. Keep signing keys out of Git.
