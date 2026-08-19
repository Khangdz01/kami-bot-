# Kami Baritone Addon — Deobfuscated Source & Verified Build

> **DEOBFUSCATION / DECOMPILATION BY AI**  
> **STATUS: FULLY DEOBFUSCATED, CLEANED & SUCCESSFULLY BUILT**

This repository contains the reverse-engineered, fully deobfuscated, and verified Java source code and build system for `kami-baritone-0.1.0-1.21.11.jar`.

---

## ⚡ Build Status: `BUILD SUCCESSFUL`

The project has been configured with **Fabric Loom 1.7.4** and compiled with **JDK 21**. All 20 deobfuscated classes compile with 0 errors and produce a functional, remapped Fabric mod binary ready for runtime.

### Quick Build Command
```bash
./gradlew build
```
*(JDK 21 is pre-configured via `gradle.properties` to ensure zero environment variable conflicts).*

### Build Output Locations
- **Production Mod JAR:** [`build/libs/kami-baritone-0.1.0-1.21.11.jar`](file:///c:/Users/khang/Downloads/kami%20baritone/build/libs/kami-baritone-0.1.0-1.21.11.jar) *(Install this to `.minecraft/mods`)*
- **Source Code JAR:** [`build/libs/kami-baritone-0.1.0-1.21.11-sources.jar`](file:///c:/Users/khang/Downloads/kami%20baritone/build/libs/kami-baritone-0.1.0-1.21.11-sources.jar)

---

## 🛡️ Security Audit & Malware / RAT Analysis

### **Verdict: CLEAN (No RAT / No Malware)**

A static AST audit across all classes was performed. The mod contains **zero malicious payloads, zero credential grabbers, and zero C2 connections**.

| Threat Vector | Status | Technical Audit Details |
|---|---|---|
| **Discord Webhooks / C2** | ❌ **NONE** | Zero external URLs, webhook endpoints, IP addresses, or C2 connections in bytecode. |
| **Network Sockets / HTTP** | ❌ **NONE** | No `Socket`, `HttpURLConnection`, `HttpClient`, or Netty handlers registered/invoked. |
| **Token / Credential Theft** | ❌ **NONE** | No access to session tokens, `user.home`, `%APPDATA%`, browser stores, or `launcher_accounts.json`. |
| **Process Execution / Shell** | ❌ **NONE** | No `Runtime.getRuntime().exec()`, `ProcessBuilder`, `cmd.exe`, or PowerShell invocations. |
| **Dynamic Payload Loading** | ❌ **NONE** | No `URLClassLoader`, `defineClass`, encrypted bytecode arrays, or native `Unsafe` manipulations. |
| **Obfuscation Rationale** | ℹ️ **Standard** | Basic name-shortening ProGuard applied by the author to minimize JAR size (79 KB) and guard Meteor client addon logic. |

---

## ⚙️ Core Functionality & Behavioral Guarantee

All original mod capabilities and logic were strictly preserved during deobfuscation:

### 1. `KamiMining` (`com.kami.baritone.modules.KamiMining`)
- **Free Mining Mode**: Scans and coordinates with Baritone to path to and mine selected block types across the world.
- **Area Mining Mode**: Operates within a user-defined Baritone selection box (`MiningRegion`) with Zig-Zag, Layer-by-Layer, or Nearest traversals.
- **3x3 Continuous Row Mining**: Mines vertical 3x3 tunnel faces row-by-row with settlement delays, smart pickaxe obstacle clearing, and auto-placement of support blocks to bridge voids.

### 2. `KamiLoot` (`com.kami.baritone.modules.KamiLoot`)
- **Drop Classification**: Filters nearby `ItemEntity` objects according to policy (`MUST_PICKUP`, `OPTIONAL`, `IGNORED`).
- **Batching & Detour Math**: Clusters item drops into distance-bounded batches and interrupts active mining paths to sweep up drops before they despawn.
- **Fast Batch Collection**: Sprint-enabled pathing with minimal-wait validation for item acquisition.

### 3. `KamiInventory` (`com.kami.baritone.modules.KamiInventory`)
- **Auto-Relief**: Triggers automatic item selling when free inventory slots fall below a configurable threshold.
- **Companion Bot IPC**: Interoperates with `kami-order-bot` and `kami-sell-bot` via reflection-based lifecycle commands (`startManagedRun`, `cancelManagedRun`, `getManagedStatus`).
- **Item Protection**: Protects shulker boxes, Ender Chests, spawners, enchanted gear, bundles, and custom named items from being sold.

---

## 📁 Source Code Structure

All clean Java sources are located in [`src/main/java/`](file:///c:/Users/khang/Downloads/kami%20baritone/src/main/java) (and mirrored in [`src_clean/`](file:///c:/Users/khang/Downloads/kami%20baritone/src_clean)):

```
src/main/java/com/kami/baritone/
├── Categories.java                         # Registers the "Kami Baritone" Meteor category
├── KamiBaritoneAddon.java                  # MeteorAddon entrypoint
│
├── bridge/                                 # Low-level interop & drivers
│   ├── BaritoneDriver.java                 # Reflection driver for BaritoneAPI, settings & selections
│   ├── InventoryHelper.java                # Player inventory analyzer and item protection filters
│   ├── ManagedBotBridge.java               # Reflection IPC bridge for Order & Sell companion bots
│   └── NavigationHelper.java               # Pathfinding facade over BaritoneDriver
│
├── core/                                   # Task coordinator & session state
│   ├── KamiContext.java                    # Shared runtime state container
│   ├── KamiCoordinator.java                # High-level task arbitrator (Mining <-> Loot <-> Sell)
│   ├── KamiTask.java                       # Task state enum (IDLE, MINING, LOOT, SELL)
│   ├── MiningRegion.java                   # 3D bounding box math helper
│   ├── MiningSession.java                  # Runtime descriptor for active mining session
│   ├── MiningStrategy.java                 # FREE vs AREA strategy enum
│   ├── MiningToolPattern.java              # ONE_BY_ONE vs THREE_BY_THREE tool pattern enum
│   └── MiningTraversal.java                # ZIG_ZAG, LAYER_BY_LAYER, NEAREST traversal enum
│
├── loot/                                   # Loot tracking subsystem
│   ├── ItemLootPolicy.java                 # MUST_PICKUP, OPTIONAL, IGNORED enum
│   ├── LootBatch.java                      # Bounded batch container & inventory differential tracking
│   └── LootCandidate.java                  # ItemEntity lifecycle tracker & resolution state
│
└── modules/                                # Meteor client UI modules
    ├── KamiInventory.java                  # Auto-sell & Order coordination module
    ├── KamiLoot.java                       # Drop batching & collection module
    └── KamiMining.java                     # Area & 3x3 Continuous Row mining module
```

---

## 📦 Compatibility & Environment

- **Minecraft Version**: `1.21.11` (Yarn `1.21.1+build.3`)
- **Mod Loader**: Fabric Loader ($\ge$ `0.16.5`)
- **Java Requirement**: Java 21+
- **Framework**: Meteor Client (`*`)
