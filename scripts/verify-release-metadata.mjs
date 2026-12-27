#!/usr/bin/env node

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { LISTINGS_BY_LOCALE, lintAllListings } from "./play-aso-15-idiomas.mjs";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const issues = [];

function read(relativePath) {
  const absolutePath = path.join(root, relativePath);
  if (!fs.existsSync(absolutePath)) {
    issues.push(`Required file is missing: ${relativePath}`);
    return "";
  }
  return fs.readFileSync(absolutePath, "utf8");
}

function parseVersion(record) {
  return record.split(".").map(Number);
}

function compareVersions(left, right) {
  const a = parseVersion(left);
  const b = parseVersion(right);
  for (let i = 0; i < Math.max(a.length, b.length); i += 1) {
    const difference = (a[i] ?? 0) - (b[i] ?? 0);
    if (difference !== 0) return difference;
  }
  return 0;
}

const gradle = read("app/build.gradle.kts");
const changelog = read("CHANGELOG.md");
const listingUpdater = read("scripts/play-update-store-listings.mjs");

const defaultConfig = gradle.match(/defaultConfig\s*\{([\s\S]*?)^\s{4}\}/m)?.[1] ?? "";
const gradleVersionCode = defaultConfig.match(/^\s*versionCode\s*=\s*(\d+)\s*$/m)?.[1];
const gradleVersionName = defaultConfig.match(/^\s*versionName\s*=\s*"([^"]+)"\s*$/m)?.[1];
const gradleAbis = [...defaultConfig.matchAll(/^\s*abiFilters\s*\+=\s*"([^"]+)"\s*$/gm)]
  .map((match) => match[1])
  .sort();

if (!gradleVersionCode || !gradleVersionName) {
  issues.push("Could not read versionCode and versionName from app/build.gradle.kts defaultConfig.");
}
if (gradleAbis.length === 0) {
  issues.push("Could not read an explicit ABI filter from app/build.gradle.kts defaultConfig.");
}

const releaseRecords = [...changelog.matchAll(/^##\s+v(\d+\.\d+\.\d+)\s+\(vc\s+(\d+)\)(?:\s+.*)?$/gim)]
  .map((match) => ({ versionName: match[1], versionCode: match[2] }))
  .sort((left, right) => compareVersions(right.versionName, left.versionName));

if (releaseRecords.length === 0) {
  issues.push("CHANGELOG.md needs an explicit current release heading: `## vX.Y.Z (vc N)`. No release record found.");
} else if (gradleVersionName && gradleVersionCode) {
  const release = releaseRecords[0];
  if (release.versionName !== gradleVersionName || release.versionCode !== gradleVersionCode) {
    issues.push(
      `Release drift: Gradle is ${gradleVersionName} (vc ${gradleVersionCode}), ` +
        `but the newest CHANGELOG release record is ${release.versionName} (vc ${release.versionCode}).`
    );
  }

  const escapedVersionName = gradleVersionName.replace(/\./g, "\\.");
  const releaseHeadingPattern = new RegExp(
    `^##\\s+v${escapedVersionName}\\s+\\(vc\\s+${gradleVersionCode}\\)(?:\\s+.*)?$`,
    "mi"
  );
  const headingMatch = changelog.match(releaseHeadingPattern);
  if (headingMatch) {
    const sectionStart = headingMatch.index ?? 0;
    const nextHeading = changelog.indexOf("\n## ", sectionStart + headingMatch[0].length);
    const releaseSection = changelog.slice(sectionStart, nextHeading < 0 ? undefined : nextHeading);
    const abiRecord = releaseSection.match(/^\s*-\s*ABIs?:\s*(.+?)\s*$/im);
    if (!abiRecord) {
      issues.push(`CHANGELOG.md release ${gradleVersionName} (vc ${gradleVersionCode}) must record its ABI filter(s).`);
    } else {
      const documentedAbis = abiRecord[1]
        .split(",")
        .map((abi) => abi.trim().replace(/\.$/, ""))
        .filter(Boolean)
        .sort();
      if (documentedAbis.join(",") !== gradleAbis.join(",")) {
        issues.push(
          `ABI drift: Gradle is [${gradleAbis.join(", ")}], ` +
            `but the current CHANGELOG release record is [${documentedAbis.join(", ")}].`
        );
      }
    }
  }
}

if (!/import\s*\{\s*LISTINGS_BY_LOCALE\s*\}\s*from\s*["']\.\/play-aso-15-idiomas\.mjs["']/.test(listingUpdater)) {
  issues.push("play-update-store-listings.mjs must reuse the canonical LISTINGS_BY_LOCALE metadata source.");
}

const listingLint = lintAllListings(LISTINGS_BY_LOCALE);
if (!listingLint.allPassed) {
  for (const locale of listingLint.locales.filter((entry) => !entry.ok)) {
    issues.push(`${locale.lang}: ${locale.issues.join(", ")}`);
  }
  if (Object.keys(LISTINGS_BY_LOCALE).length !== 15) {
    issues.push(`Canonical store metadata must contain 15 locales; found ${Object.keys(LISTINGS_BY_LOCALE).length}.`);
  }
}

if (issues.length > 0) {
  console.error("Release metadata contract failed:");
  for (const issue of issues) console.error(`- ${issue}`);
  process.exitCode = 1;
} else {
  console.log(
    `Release metadata contract passed: ${gradleVersionName} (vc ${gradleVersionCode}); ` +
      `ABIs [${gradleAbis.join(", ")}]; ${listingLint.totalLanguages} locales; no unsupported claims.`
  );
}
