#!/usr/bin/env python3
"""
Generate the Firebase Remote Config payload for PenguinIQ AI.

Run from the repo root:
    python3 scripts/generate_firebase_config.py

Outputs the complete `penguiniq_config_v1` JSON that should be pasted
verbatim into the Firebase Console:
    Remote Config -> parameter name: penguiniq_config_v1 -> value = this JSON

What it does:
    1. Reads the three byte-exact prompt assets under
       app/src/main/assets/prompts/.
    2. Computes their SHA-256 hashes.
    3. Assembles a payload whose schema exactly matches `WirePayload` in
       app/src/main/java/com/penguiniq/ai/net/RemoteConfig.kt — the same JSON
       the app validates at runtime (`validateWirePayload`).
    4. Prints (or writes with --out) the JSON ready to paste.

Whenever you edit any prompt .txt, re-run this script, bump --config-version
(default rc-v3), and paste the new JSON into the Firebase Console.

Zero dependencies — standard library only.

SHA-256 note:
    This script computes SHA-256 the standard way (64 lowercase hex chars),
    matching `MessageDigest("SHA-256")` output byte-for-byte. If the app
    rejects the pasted payload with `prompt integrity mismatch`, the Kotlin
    side is computing SHA-256 in a different format; in that case run
    `./gradlew :app:testDebugUnitTest --tests com.penguiniq.ai.Phase7RcPayloadTest`
    and use the JSON printed between RC_PAYLOAD_JSON_BEGIN / END — that is
    guaranteed byte-exact because it comes from `bundledPayload()` itself.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from pathlib import Path


# --- Constants mirrored from RemoteConfig.kt / RemoteConfigManager.kt ----------

# Must match CONFIG_SCHEMA_VERSION in RemoteConfig.kt. Bumped 2 -> 3 when the
# Gemini waterfall (fallbackModels) was added; previously 1 -> 2 for "gemma".
SCHEMA_VERSION = 3

PROMPT_ANSWER_KEY = "answer_prompt_v3"
PROMPT_BUDDY_KEY = "buddy_prompt_v3"
PROMPT_EXERCISE_KEY = "exercise_prompt_v3"

ASSET_ANSWER = "app/src/main/assets/prompts/answer_maker_v3.txt"
ASSET_BUDDY = "app/src/main/assets/prompts/buddy_prompt_v3.txt"
ASSET_EXERCISE = "app/src/main/assets/prompts/exercise_prompt_v3.txt"

DEFAULT_PROMPT_VERSION = "v3"
DEFAULT_CONFIG_VERSION = "rc-v3"
DEFAULT_MIN_APP_VERSION_CODE = 1

# Must match RemoteConfigManager.defaultProviders(). If the app's generation
# model id changes in Kotlin, update BOTH sides so bundled + fetched payloads
# stay consistent.
DEFAULT_PROVIDERS = [
    {
        "providerId": "gemini",
        "displayName": "Gemini",
        "keyGenerationUrl": "https://aistudio.google.com",
        "baseUrl": "https://generativelanguage.googleapis.com",
        "generationModelId": "gemini-helium",
        "fallbackModels": ["gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"],
        "protocol": "GEMINI_GENERATIVE_LANGUAGE",
        "authScheme": "API_KEY_HEADER",
        "supportsStreaming": True,
        "supportsVision": True,
        "maximumContext": 1_048_576,
        "enabled": True,
        "configVersion": "v1",
    },
    {
        "providerId": "gemma",
        "displayName": "Gemma",
        "keyGenerationUrl": "https://aistudio.google.com",
        "baseUrl": "https://generativelanguage.googleapis.com",
        "generationModelId": "gemma-4-26b-a4b-it",
        "protocol": "GEMINI_GENERATIVE_LANGUAGE",
        "authScheme": "API_KEY_HEADER",
        "supportsStreaming": False,
        "supportsVision": False,
        "maximumContext": 131_072,
        "enabled": True,
        "configVersion": "v1",
    },
]

DEFAULT_FLAGS = {
    "generationEnabled": True,
    "answerMakerEnabled": True,
    "buddyEnabled": True,
    "exerciseMakerEnabled": True,
    "retrievalEnabled": True,
}


def sha256_hex(text: str) -> str:
    """SHA-256 of the UTF-8 text, lowercase hex. Matches Kotlin sha256Hex()."""
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def read_asset(root: Path, rel_path: str) -> str:
    path = root / rel_path
    if not path.is_file():
        raise SystemExit(f"error: prompt asset not found: {path}")
    # newline="" preserves the byte-exact content (no CRLF normalization).
    with path.open("r", encoding="utf-8", newline="") as f:
        return f.read()


def build_prompt(text: str, version: str) -> dict:
    return {
        "text": text,
        "version": version,
        "sha256": sha256_hex(text),
    }


def build_payload(
    root: Path,
    config_version: str,
    prompt_version: str,
    min_app_version_code: int,
    update_latest_version_code: int = 2,
    update_title: str = "",
    update_body: str = "",
    update_url: str = "https://github.com/theSimpleCoder37/PenguinIQAI/releases",
) -> dict:
    answer_text = read_asset(root, ASSET_ANSWER)
    buddy_text = read_asset(root, ASSET_BUDDY)
    exercise_text = read_asset(root, ASSET_EXERCISE)

    return {
        "schemaVersion": SCHEMA_VERSION,
        "configVersion": config_version,
        "minAppVersionCode": min_app_version_code,
        "prompts": {
            PROMPT_ANSWER_KEY: build_prompt(answer_text, prompt_version),
            PROMPT_BUDDY_KEY: build_prompt(buddy_text, prompt_version),
            PROMPT_EXERCISE_KEY: build_prompt(exercise_text, prompt_version),
        },
        "providers": DEFAULT_PROVIDERS,
        "flags": DEFAULT_FLAGS,
        "quota": {
            "generationRpdLimit": 500,
            "embeddingRpdLimit": 1000,
            "perModelRpdLimits": {
                "gemini-helium": 20,
                "gemini-4-hydrogen": 20,
                "gemini-3.8-flash": 20,
                "gemini-3.6-flash": 20,
            },
        },
        # Update announcement: bump updateLatestVersionCode + copy per release.
        "updateLatestVersionCode": update_latest_version_code,
        "updateTitle": update_title,
        "updateBody": update_body,
        "updateUrl": update_url,
        # The app stamps fetchedAtMs on activation; 0 means "bundled/first".
        "fetchedAtMs": 0,
    }


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Generate the PenguinIQ AI Firebase Remote Config payload.",
    )
    parser.add_argument(
        "--root",
        default=".",
        help="Repo root (default: current directory).",
    )
    parser.add_argument(
        "--config-version",
        default=DEFAULT_CONFIG_VERSION,
        help=f"configVersion string (default: {DEFAULT_CONFIG_VERSION}). "
             "Bump this every time you upload a new payload.",
    )
    parser.add_argument(
        "--prompt-version",
        default=DEFAULT_PROMPT_VERSION,
        help=f"Per-prompt version string (default: {DEFAULT_PROMPT_VERSION}).",
    )
    parser.add_argument(
        "--min-app-version-code",
        type=int,
        default=DEFAULT_MIN_APP_VERSION_CODE,
        help=f"Minimum app version code (default: {DEFAULT_MIN_APP_VERSION_CODE}).",
    )
    parser.add_argument("--update-latest-version-code", type=int, default=2)
    parser.add_argument("--update-title", default="")
    parser.add_argument("--update-body", default="")
    parser.add_argument(
        "--update-url",
        default="",
        help="HTTPS download page. Empty = the app falls back to "
        "OFFICIAL_WEBSITE_URL (net/RemoteConfig.kt, the official website).",
    )
    parser.add_argument(
        "--out",
        default=None,
        help="Write output to this file. If omitted, prints to stdout.",
    )
    parser.add_argument(
        "--compact",
        action="store_true",
        help="Emit compact single-line JSON (Firebase value field friendly).",
    )
    args = parser.parse_args()

    root = Path(args.root).resolve()
    payload = build_payload(
        root=root,
        config_version=args.config_version,
        prompt_version=args.prompt_version,
        min_app_version_code=args.min_app_version_code,
        update_latest_version_code=args.update_latest_version_code,
        update_title=args.update_title,
        update_body=args.update_body,
        update_url=args.update_url,
    )

    if args.compact:
        text = json.dumps(payload, separators=(",", ":"), ensure_ascii=False)
    else:
        text = json.dumps(payload, indent=2, ensure_ascii=False)

    if args.out:
        Path(args.out).write_text(text, encoding="utf-8")
        print(f"wrote {len(text)} chars to {args.out}", file=sys.stderr)
        for key, prompt in payload["prompts"].items():
            print(
                f"  {key}: {len(prompt['text'])} chars, sha256={prompt['sha256'][:12]}…",
                file=sys.stderr,
            )
        print(
            f"  configVersion={payload['configVersion']} "
            f"minAppVersionCode={payload['minAppVersionCode']}",
            file=sys.stderr,
        )
    else:
        print(text)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())