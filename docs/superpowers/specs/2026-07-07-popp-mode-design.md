# PoPP Mode Design

**Date:** 2026-07-07  
**Status:** Approved

## Overview

Add a PoPP (Proof of Patient Presence) mode to the Cardlink desktop client. In PoPP mode the SMS verification handshake is skipped entirely: the client sends `registerEGK` directly on WebSocket open, without requesting or confirming an SMS code.

## CLI Interface

PoPP mode is activated by passing `popp` (case-insensitive) as the first argument. No phone number is needed. The konnektor argument remains optional and defaults to `Secunet`.

```
# PoPP mode, default Secunet konnektor
java -jar desktop-client-1.0.0.jar popp

# PoPP mode, explicit konnektor
java -jar desktop-client-1.0.0.jar popp KocoBox

# Existing SMS mode — unchanged
java -jar desktop-client-1.0.0.jar <phone-number> Secunet
```

## Changes

### `App.java`

Detect PoPP mode in `start()`:

```
boolean poppMode = args.length > 0 && args[0].equalsIgnoreCase("popp");
String phoneNumber = poppMode ? null : (args.length > 0 ? args[0] : null);
String konnektor = args.length > (poppMode ? 1 : 1) ? args[poppMode ? 1 : 1] : "Secunet";
```

Create the endpoint accordingly:
- PoPP mode: `new CardlinkWebSocketClientEndpoint(true, card)`
- SMS mode: existing constructors unchanged

### `CardlinkWebSocketClientEndpoint.java`

**New field:** `private final boolean poppMode`

**New constructor:** `CardlinkWebSocketClientEndpoint(boolean poppMode, Card card)` — sets `poppMode = true`, `phoneNumber = null`. Existing constructors set `poppMode = false`.

**`onOpen` branching:**
- PoPP mode: call `sendRegisterEGK(session)` directly, no stdin read
- SMS mode: existing flow (requestSMSCode → read stdin → confirmSMSCode + registerEGK)

**New private helper:** `sendRegisterEGK(Session session)` — extracts the `buildMessage("registerEGK", ...) + sendText` call so both paths share it without duplication.

## Protocol Flows

**SMS mode (unchanged):**
1. `onOpen` → send `requestSMSCode`
2. Read 6-digit code from stdin
3. Send `confirmSMSCode` + `registerEGK`
4. Handle `sendAPDU` / `eRezeptBundlesFromAVS` responses

**PoPP mode (new):**
1. `onOpen` → send `registerEGK` directly
2. Handle `sendAPDU` / `eRezeptBundlesFromAVS` responses

## Scope

- No changes to `GematikCardUtil.java`
- No changes to message handling (`onMessage`, `onClose`, `onError`)
- No new classes or files