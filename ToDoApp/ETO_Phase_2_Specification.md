# ETO — PHASE 2

## Complete Product Expansion and Implementation Specification

* **Product:** ETO
* **Tagline:** PLAN. ORGANISE. ACHIEVE.
* **Platform:** Android
* **Existing package:** `com.oibsip.todoapp`
* **Project:** Existing OIBSIP ToDoApp Android project
* **Phase:** 2 — Full Productivity and Life-Planning Platform

---

## 1. PROJECT OBJECTIVE

Transform the existing ETO application from a basic task-management application into a comprehensive personal productivity and life-planning platform.

ETO should enable users to organise their lives around interconnected goals, measurable targets, plans, tasks, notes and progress insights.

The application should provide a coherent system for answering six questions:

1. What do I want to achieve?
2. How will I measure success?
3. How do I intend to achieve it?
4. What actions should I take?
5. What information should I record?
6. How much progress have I made?

The final product should feel like one integrated personal workspace, not a collection of unrelated productivity tools.

This is an extension of the existing application, not a complete rewrite.

---

## 2. NON-NEGOTIABLE DEVELOPMENT RULES

Before implementation:

1. Inspect the existing project architecture.
2. Understand the current navigation, authentication, Room database, Firebase integration and migration functionality.
3. Identify existing reusable components and services.
4. Prepare a concise implementation plan.
5. Implement incrementally, testing each major stage.

Preserve the following:

* Existing application package ID: `com.oibsip.todoapp`.
* Firebase Authentication.
* Google Sign-In.
* Email/password authentication.
* Guest access.
* Room local database.
* Existing task-management functionality.
* Firestore integration.
* Existing profile management.
* Guest-to-account migration functionality.
* Existing working application interactions.

Constraints:

* Do not modify the separate UnitConverter project.
* Do not delete existing user data or unnecessarily change database schemas.
* Do not replace working functionality with mock data, static screens or non-functional placeholders.
* Do not commit or push changes to Git.

---

## 3. BRANDING AND DESIGN SYSTEM

### 3.1 Brand identity

* **Brand name:** ETO.
* **Meaning:** Derived from the Yoruba word *Ètò*, associated with planning, arrangement, organisation and putting things in order.
* **Tagline:** PLAN. ORGANISE. ACHIEVE.

The brand should communicate clarity, purpose, structure, progress and simplicity.

### 3.2 Existing logo

* **Location:** `app/src/main/res/drawable-nodpi/eto_logo.jpg`
* **Dimensions:** 1024 × 559 pixels.

Preserve this original asset and use it as the source for appropriate derivatives. Do not introduce an unrelated replacement logo.

### 3.3 Welcome page refinement

The current welcome page displays the brand icon followed by separate ETO text and tagline.

Remove the redundant standalone:

* ETO
* Plan, Organise, Achieve

These are already included in the existing logo.

Instead:

* Increase the logo display size.
* Maintain appropriate spacing.
* Keep the following description exactly:

> "Organise your goals, plans, tasks, notes, and progress in one calm workspace."

Create a balanced, welcoming composition without excessive decoration.

### 3.4 In-app branding

On application pages, use a small, unobtrusive ETO brand icon in one corner.

The icon should be subtle and consistent. It should not compete with page titles, navigation or content. Do not repeatedly display the complete logo and tagline throughout the application.

### 3.5 Colour palette

Retain the existing preferred indigo and violet identity.

Existing colours:

* **Primary:** `#2E1A5B`
* **Primary dark:** `#1B0E3D`
* **Secondary violet:** `#7C3AED`
* **Dark violet:** `#6322CC`
* **Soft lavender:** `#F2EBFD`
* **Pressed lavender:** `#E4D9FC`
* **Background:** `#F7F7FB`
* **Surface:** `#FFFFFF`

Supporting colours may be refined when necessary.

Use consistent colours for:

* Primary and secondary actions.
* Selected navigation items.
* Cards.
* Inputs.
* Progress indicators.
* Status labels.
* Feedback messages.
* Empty states.

Maintain sufficient contrast and accessibility.

### 3.6 Visual direction

The interface should be:

* Modern.
* Minimalist.
* Premium.
* Calm.
* Intuitive.
* Mobile-first.
* Consistent.

Avoid excessive gradients, unnecessary decorative elements, oversized cards and cluttered dashboards.

Use a consistent typography scale, spacing system, icon style, corner radius and component hierarchy. Support appropriate light and dark appearance if the existing architecture permits it without unnecessary complexity.

---

## 4. APPLICATION NAVIGATION

Establish the following primary application sections:

1. **Home**
2. **Tasks**
3. **Goals**
4. **Plans**
5. **Notes**
6. **Insights**

Profile and Settings should remain accessible separately.

Use a clean navigation structure appropriate for Android. A bottom navigation bar may be used if it provides a good experience on mobile. If all six sections cannot fit comfortably, use a suitable combination of bottom navigation and a secondary navigation mechanism.

Do not overcrowd the interface. Every navigation destination must lead to a functional screen.

---

## 5. HOME DASHBOARD

The Home dashboard should provide a useful overview of the user's productivity.

### Welcome area

* Personalised greeting.
* Small ETO brand icon.
* Relevant date information.

### Today's overview

* Tasks due today.
* Completed tasks.
* Pending tasks.
* Overdue tasks.

### Goals overview

* Active goals.
* Overall goal progress.
* Upcoming milestones.

### Plans overview

* Active plans.
* Current plan progress.
* Upcoming plan activities.

### Quick actions

* Add task.
* Create goal.
* Create plan.
* Add note.

### Recent activity

* Recently completed tasks.
* Recently updated goals.
* Recent notes or plans where appropriate.

Keep the dashboard concise and useful. Avoid turning it into an overcrowded analytics page. All displayed statistics must come from actual stored data.

---

## 6. GOALS AND TARGETS MODULE

This is a core module.

### 6.1 Goals

Users should be able to:

* Create goals.
* View goal details.
* Edit goals.
* Archive goals.
* Delete goals with appropriate confirmation.
* Set goal descriptions.
* Assign categories.
* Set start dates and deadlines.
* Track progress.
* Change goal status.

Suggested statuses:

* Not Started.
* In Progress.
* Completed.
* On Hold.

Suggested categories may include:

* Personal.
* Academic.
* Career.
* Financial.
* Health and Fitness.
* Learning.
* Business.
* Other.

Categories should be extensible.

### 6.2 Targets

Each goal should support measurable targets.

A target should support:

* Target title.
* Description.
* Target value.
* Current value.
* Unit of measurement.
* Optional deadline.
* Progress percentage.
* Completion status.

#### Examples

**Goal:** Complete a research project.  
**Targets:**

* Complete literature review.
* Analyse 20 research papers.
* Complete mathematical modelling.
* Prepare the final manuscript.

**Goal:** Improve physical fitness.  
**Target:**

* Run 50 kilometres.

The user should be able to update progress without unnecessarily editing the entire goal.

### 6.3 Milestones

Allow users to create milestones within goals.

Milestones should have:

* Title.
* Description.
* Due date.
* Completion status.
* Completion timestamp.

Display goal progress based on its actual targets and milestones using a clearly defined calculation. Do not arbitrarily mix unrelated progress measures.

### 6.4 Task relationships

Allow users to link tasks to goals and targets. Completing a linked task should not automatically mark an entire goal as completed unless the goal's actual completion criteria are satisfied.

---

## 7. PLANS MODULE

Plans describe how users intend to achieve their goals.

Support:

* Daily plans.
* Weekly plans.
* Monthly plans.
* Long-term plans.
* Custom plans.

Users should be able to:

* Create plans.
* Edit plans.
* View plan details.
* Archive plans.
* Set start and end dates.
* Add descriptions.
* Define plan objectives.
* Add actionable steps.
* Assign priorities.
* Track completion.
* Link plans to goals.
* Link plan steps to tasks.

A plan should contain actionable steps, not merely descriptive text. Provide useful views of active, upcoming and completed plans. Plans may exist independently of goals.

---

## 8. TASK MANAGEMENT ENHANCEMENTS

Extend the existing task-management functionality. Preserve all working task features.

Support:

* Task title.
* Description.
* Due date.
* Priority.
* Status.
* Category.
* Optional reminder.
* Completion timestamp.
* Goal association.
* Target association.
* Plan association.

Suggested priorities:

* Low.
* Medium.
* High.
* Urgent.

Suggested statuses:

* Pending.
* In Progress.
* Completed.

Provide useful filters:

* All.
* Today.
* Upcoming.
* Overdue.
* Completed.

Allow independent tasks that are not connected to any goal or plan. Task completion should update relevant dashboard and insights data.

---

## 9. NOTES MODULE

Build a functional notes system.

Users should be able to:

* Create notes.
* View notes.
* Edit notes.
* Delete notes.
* Search notes.
* Organise notes.
* Pin important notes.

A note should support:

* Title.
* Body/content.
* Creation date.
* Last updated date.
* Optional category or tags.
* Optional associations.

Notes may be:

1. Independent notes.
2. Notes linked to goals.
3. Notes linked to plans.
4. Notes linked to tasks.

Display linked notes within their associated records where useful. Do not unnecessarily restrict notes to a particular module.

---

## 10. INSIGHTS MODULE

Create an insights and productivity analytics section using actual application data.

### Task insights

* Total tasks.
* Completed tasks.
* Pending tasks.
* Overdue tasks.
* Completion rate.

### Goal insights

* Active goals.
* Completed goals.
* Goal progress.
* Upcoming milestones.

### Plan insights

* Active plans.
* Completed plans.
* Plan completion rate.

### Productivity trends

* Daily task completion.
* Weekly progress.
* Monthly activity.

Use suitable charts, progress bars and summaries. Avoid misleading statistics. Define how each metric is calculated. Handle empty states gracefully when insufficient data exists. Insights must be derived from Room/Firestore data, not hardcoded examples.

---

## 11. REMINDERS AND NOTIFICATIONS

Introduce reminders for:

* Tasks.
* Goal deadlines.
* Milestones.
* Plans.

Allow users to configure reminder times. Respect Android notification permissions and operating-system restrictions. Use appropriate scheduling mechanisms such as WorkManager or AlarmManager depending on the required timing precision. Avoid duplicate notifications. Provide notification preferences in Settings.

---

## 12. DATA ARCHITECTURE

The existing application uses Room for local persistence and Firebase services for cloud functionality. Extend this architecture rather than replacing it unnecessarily.

### 12.1 Room database

Create or extend entities and DAOs for:

* Goals.
* Targets.
* Milestones.
* Plans.
* Plan steps.
* Notes.
* Updated task relationships.
* Reminder records where required.

Use appropriate foreign keys and indexes. Define relationships carefully. Ensure deletion and archival behaviour do not accidentally destroy unrelated records. Use database migrations for schema changes. Never use destructive migration in production. Preserve existing task and profile data.

### 12.2 Data ownership

Maintain clear separation between:

* Guest-owned local data.
* Authenticated user data.

Every record should have appropriate ownership information. Prevent one authenticated user from accessing another user's data.

### 12.3 Firestore

Extend the existing Firestore structure consistently. A possible organisation is:

* `users/{uid}/goals/{goalId}`
* `users/{uid}/plans/{planId}`
* `users/{uid}/notes/{noteId}`
* `users/{uid}/tasks/{taskId}`

Related records may use subcollections or carefully designed document relationships. Choose the approach that best fits the existing implementation. Update Firestore security rules to enforce authenticated user ownership. Do not introduce permissive rules.

### 12.4 Synchronisation

Preserve the existing local-first approach. Implement safe synchronisation where appropriate.

Consider:

* Pending local changes.
* Sync status.
* Last updated timestamps.
* Conflict detection.
* Retry behaviour.
* Offline operation.
* Guest-to-account migration.

Do not claim that data is synchronised when it only exists locally. Avoid duplicate records during migration and synchronisation. If full synchronisation cannot be completed safely within this phase, implement a clearly defined staged approach and document what remains.

---

## 13. SEARCH AND ORGANISATION

Provide useful organisation mechanisms throughout the application. At minimum, implement relevant search and filters within each module. Where practical, prepare a common search architecture that can later support unified search across all modules. Do not create an empty search interface that does nothing.

---

## 14. PROFILE AND SETTINGS

Preserve the existing profile functionality.

Improve Settings to include:

* Account information.
* Appearance preferences.
* Notification preferences.
* Data and synchronisation status.
* Account management.
* Sign-out.
* Guest account information where relevant.

Do not break authentication or guest access.

---

## 15. USER EXPERIENCE REQUIREMENTS

Every module must have:

* A useful empty state.
* A clear primary action.
* Loading feedback where applicable.
* Error handling.
* Success feedback.
* Input validation.
* Confirmation for destructive actions.

Forms should be straightforward. Avoid unnecessarily long forms. Use sensible defaults. Ensure touch targets are comfortable. Support small phone screens and different display densities. Use consistent navigation and back behaviour.

---

## 16. IMPLEMENTATION STAGES

Implement Phase 2 in the following order:

### Stage 1: Foundation and navigation

* Audit the existing application.
* Refine branding.
* Update welcome page as specified.
* Introduce subtle in-app branding.
* Establish the main navigation.
* Build the new Home dashboard foundation.

### Stage 2: Goals and Targets

* Goal creation and management.
* Targets.
* Milestones.
* Progress tracking.
* Task relationships.

### Stage 3: Plans

* Plan creation and management.
* Plan steps.
* Goal relationships.
* Task relationships.
* Progress tracking.

### Stage 4: Notes

* Note creation and editing.
* Search and organisation.
* Record associations.

### Stage 5: Task improvements

* Improve existing task functionality.
* Introduce relationships with goals, targets and plans.
* Ensure consistent task status and priority handling.

### Stage 6: Insights

* Dashboard analytics.
* Goal progress.
* Plan progress.
* Task trends.

### Stage 7: Reminders

* Scheduling.
* Notification permissions.
* User preferences.

### Stage 8: Data integration

* Room persistence.
* Firestore integration.
* User ownership.
* Guest migration.
* Synchronisation and conflict handling.

### Stage 9: Testing and release

* Functional tests.
* Database migration tests.
* Authentication tests.
* Guest-mode tests.
* Relationship integrity tests.
* UI testing.
* Build and APK validation.

---

## 17. TESTING REQUIREMENTS

Test the following:

1. Existing user can sign in.
2. Google Sign-In remains functional.
3. Guest access remains functional.
4. Guest can create and manage records locally.
5. Authenticated users can create and manage their records.
6. Goals retain their targets and milestones.
7. Tasks can be linked to goals and plans.
8. Plans retain their steps.
9. Notes can be associated with records.
10. Insights reflect actual stored data.
11. Data survives application restarts.
12. Database migrations preserve existing records.
13. Guest migration does not duplicate records.
14. Users cannot access another user's data.
15. Reminders behave correctly.
16. Navigation works across all modules.

Test on actual Android viewports where possible. Do not claim visual testing has been performed if it has not.

---

## 18. FINAL BUILD

Use the existing build environment.

* **Build command:** `gradle assembleDebug`
* **Expected APK:** `app/build/outputs/apk/debug/app-debug.apk`

Resolve build errors caused by implementation changes.

Provide a final report containing:

* Features implemented.
* Files and major components modified.
* Database changes and migration details.
* Firestore structure and security-rule changes.
* Features fully functional.
* Features requiring further configuration.
* Tests performed and their results.
* APK path and file size.
* Known limitations.

---

## 19. EXECUTION INSTRUCTIONS

Work directly within the existing project.

* Do not stop after producing an audit or proposal.
* Do not implement the entire application as one uncontrolled batch.
* Work through the defined stages systematically.

After each major stage:

1. Review the implementation.
2. Check for regressions.
3. Run relevant tests.
4. Fix errors before continuing.

Additional rules:

* Do not replace functional code merely to achieve a different architecture.
* Do not invent credentials, Firebase settings or external service configurations.
* Do not introduce unnecessary dependencies.
* Do not commit or push to Git.
* If a critical architectural issue makes a requirement unsafe or impossible, explain the issue and propose the smallest appropriate solution before proceeding.

---

## FINAL PRODUCT VISION

ETO should become a polished, dependable personal productivity workspace where goals give direction, targets measure success, plans provide structure, tasks drive action, notes preserve information and insights reveal progress.

The experience should remain calm, intuitive and practical.

**PLAN. ORGANISE. ACHIEVE.**