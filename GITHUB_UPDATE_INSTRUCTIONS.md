# Updating the existing FloodAct Ghana GitHub repository

The existing public repository contains a Node.js/Express scaffold. This package is the complete Java/Maven source tree intended to replace that scaffold. Use the process below to preserve Git history while replacing the branch contents.

## 1. Back up the current repository

Clone the existing repository into a fresh folder and keep the `.git` directory:

```powershell
git clone https://github.com/francisboateng1/FloodAct-Ghana.git
cd FloodAct-Ghana
```

Create a backup branch before replacing files:

```powershell
git switch -c backup/node-express-scaffold
git push -u origin backup/node-express-scaffold
git switch main
```

## 2. Replace the working-tree contents

Download and extract `FloodAct-Ghana-Java-Source.zip` into a temporary folder first. Confirm that the extracted root contains `pom.xml`, `src/`, `README.md` and `.gitignore`.

From the cloned repository root, remove the old working-tree files but preserve `.git`, then copy the extracted Java package contents into the repository root:

```powershell
Get-ChildItem -Force | Where-Object { $_.Name -ne '.git' } | Remove-Item -Recurse -Force
$source = 'C:/path/to/extracted-java-source'
Get-ChildItem -LiteralPath $source -Force | Copy-Item -Destination . -Recurse -Force
```

Do not copy a local `.env`, IntelliJ `.idea/` folder or Maven `target/` folder. They are intentionally excluded from this source package.

## 3. Review and verify before pushing

```powershell
git status --short
git diff --stat
git add -A
git diff --cached --stat
git commit -m "Replace Node.js scaffold with Java FloodAct application"
git push origin main
```

After the push, open the repository's **Actions** tab and confirm that **Java CI** succeeds. The CI job uses JDK 25 and executes `./mvnw -B clean verify`.

## 4. Update the GitHub About description

Use this description for the repository:

> Java 25+/JavaFX desktop flood-intelligence and early-warning decision-support workspace for Ghana, with local SQLite storage and optional geospatial and alert-provider integrations.

The JavaFX map is intentionally shipped as `src/main/resources/maps/ghana-map.html` and contains the web code used inside JavaFX WebView. The application backend and desktop application source remain Java; there is no Node.js/Express server in this project.
