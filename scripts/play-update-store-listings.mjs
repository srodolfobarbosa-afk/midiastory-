import fs from "node:fs";
import crypto from "node:crypto";
import { LISTINGS_BY_LOCALE } from "./play-aso-15-idiomas.mjs";

const keyPath = ".secrets/play-service-account.json";
const packageName = "com.rdf112.midiastore";

async function getAccessToken() {
  const key = JSON.parse(fs.readFileSync(keyPath, 'utf8'));

  const now = Math.floor(Date.now() / 1000);
  const header = Buffer.from(JSON.stringify({ alg: "RS256", typ: "JWT" })).toString("base64url");
  const payload = Buffer.from(
    JSON.stringify({
      iss: key.client_email,
      scope: "https://www.googleapis.com/auth/androidpublisher",
      aud: key.token_uri,
      iat: now,
      exp: now + 3600,
    })
  ).toString("base64url");

  const sign = crypto.createSign("RSA-SHA256");
  sign.update(`${header}.${payload}`);
  const signature = sign.sign(key.private_key, "base64url");
  const jwt = `${header}.${payload}.${signature}`;

  const res = await fetch(key.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`,
  });
  const data = await res.json();
  if (!data.access_token) throw new Error(JSON.stringify(data));
  return data.access_token;
}

const listingsByLanguage = LISTINGS_BY_LOCALE;

function validateListings() {
  const requiredLocales = ["pt-BR", "en-US", "id-ID"];
  for (const locale of requiredLocales) {
    if (!listingsByLanguage[locale]) throw new Error("Required listing locale missing: " + locale);
  }
  for (const [locale, listing] of Object.entries(listingsByLanguage)) {
    if (!listing.title || listing.title.length > 30) {
      throw new Error(locale + ": title must be present and no longer than 30 characters.");
    }
    if (!listing.shortDescription || listing.shortDescription.length > 80) {
      throw new Error(locale + ": short description must be present and no longer than 80 characters.");
    }
    if (!listing.fullDescription || listing.fullDescription.length > 4000) {
      throw new Error(locale + ": full description must be present and no longer than 4000 characters.");
    }
    const allText = listing.title + "\n" + listing.shortDescription + "\n" + listing.fullDescription;
    const unsupportedClaim =
      /\b(studio|editor|photo filters|audio extractor|qr code|exif|photos to pdf|cache|h\.?265|compress(?:ion|or)?|similar photos?|ram booster|cpu cooler|performance boost(?:er|ing)?)\b/i;
    const unsupportedSizeClaim = /(?:<|less than|under|below|menos de|moins de)\s*7\s*(?:mb|mo)/i;
    if (unsupportedClaim.test(allText) || unsupportedSizeClaim.test(allText)) {
      throw new Error(locale + ": listing contains an out-of-scope or unverified product claim.");
    }
  }
}

async function main() {
  const args = process.argv.slice(2);
  if (args.some((arg) => arg !== "--commit") || args.length > 1) {
    throw new Error("Usage: node scripts/play-update-store-listings.mjs [--commit]");
  }
  validateListings();

  if (!args.includes("--commit")) {
    console.log("DRY RUN: no credentials read and no Play Console requests made.");
    for (const [locale, listing] of Object.entries(listingsByLanguage)) {
      console.log("\n[" + locale + "] " + listing.title);
      console.log(listing.shortDescription);
      console.log(listing.fullDescription);
    }
    console.log("\nPass --commit only when an owner-approved Play Console update is intended.");
    return;
  }

  const token = await getAccessToken();
  const editRes = await fetch(
    "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + packageName + "/edits",
    {
      method: "POST",
      headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
      body: "{}",
    }
  );
  const edit = await editRes.json();
  if (!editRes.ok) throw new Error("Could not create Play edit: " + JSON.stringify(edit));

  try {
    for (const [lang, listing] of Object.entries(listingsByLanguage)) {
      const res = await fetch(
        "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + packageName + "/edits/" + edit.id + "/listings/" + lang,
        {
          method: "PUT",
          headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
          body: JSON.stringify({
            language: lang,
            title: listing.title,
            shortDescription: listing.shortDescription,
            fullDescription: listing.fullDescription,
          }),
        }
      );
      if (!res.ok) throw new Error("Play listing update failed for " + lang + ": " + res.status + " " + await res.text());
      console.log("Listing " + lang + " updated in edit " + edit.id);
    }

    const commitRes = await fetch(
      "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + packageName + "/edits/" + edit.id + ":commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW",
      {
        method: "POST",
        headers: { Authorization: "Bearer " + token },
      }
    );
    if (!commitRes.ok) throw new Error("Play listing commit failed: " + commitRes.status + " " + await commitRes.text());
    console.log("Play listing edit committed:", await commitRes.text());
  } catch (err) {
    await fetch(
      "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + packageName + "/edits/" + edit.id,
      { method: "DELETE", headers: { Authorization: "Bearer " + token } }
    ).catch(() => {});
    throw err;
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
