# Repair Angular Scaffold Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the checked-in Angular application into the configured `src/app/` layout so the build and test runner use the same source tree.

**Architecture:** The Angular workspace already points at `src` and `src/main.ts`, but the component files live in a root-level `app/` directory. Moving the files into `src/app/` aligns the application with `angular.json` and `tsconfig.spec.json`.

**Tech Stack:** Angular 21, npm, Vitest.

**Spec:** Approved foundation-first design in the implementation conversation dated 2026-11-30.

## Global Constraints

- Angular 21 with npm.
- Do not use em dashes.
- Each full sentence in Markdown files should be on its own physical line.
- Frontend verification commands: `npm run build` and `npm test -- --watch=false`.

## Review Focus

- The test runner must find `src/app/app.spec.ts` after the move.
- The production build must resolve `src/main.ts` imports from `src/app/`.
- Generated Angular cache files must not remain tracked.

---

### Task 1: Repair Angular scaffold

**Files:**
- Move: `app/app.ts`, `app/app.html`, `app/app.css`, `app/app.config.ts`, `app/app.routes.ts`, `app/app.spec.ts`.
- Modify: `src/main.ts`, `.gitignore`.
- Create: `public/.gitkeep`.
- Test: `src/app/app.spec.ts`.

**Interfaces:**
- Consumes: Existing Angular CLI application files.
- Produces: `App` exported from `src/app/app.ts` with `src/main.ts` importing `./app/app.config` and `./app/app`.

- [ ] **Step 1: Run the existing test command to confirm no tests are discovered**

Run: `npm test -- --watch=false`  
Expected: FAIL with "No tests found matching the following patterns".

- [ ] **Step 2: Move the application files into `src/app/`**

```bash
mkdir -p src/app public
git mv app/app.ts src/app/app.ts
git mv app/app.html src/app/app.html
git mv app/app.css src/app/app.css
git mv app/app.config.ts src/app/app.config.ts
git mv app/app.routes.ts src/app/app.routes.ts
git mv app/app.spec.ts src/app/app.spec.ts
touch public/.gitkeep
rmdir app
```

- [ ] **Step 3: Update the application entrypoint imports**

Change `src/main.ts` to import `./app/app.config` and `./app/app`.

- [ ] **Step 4: Stop tracking generated Angular cache output**

Add `/.angular/` and `/out-tsc/` to `.gitignore`.

Run `git rm -r --cached .angular` to remove the generated cache from the index.

- [ ] **Step 5: Verify the scaffold repair**

Run: `npm test -- --watch=false`  
Expected: PASS with 2 tests.

Run: `npm run build`  
Expected: PASS and output the application bundle.

- [ ] **Step 6: Commit**

```bash
git add src/app src/main.ts public/.gitkeep .gitignore
git commit -m "fix: repair angular scaffold layout"
```
