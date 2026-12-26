# Local public-facility survey fixture

Copy the `survey/` Java source directory and JUnit tests into the equivalent
paths in the Android project. Register an internal non-exported Activity:
`<activity android:name=".survey.NeutralSurveyActivity" android:exported="false" />`.
From the currently selected authorized fixture workspace preview, use:
```java
Intent intent=new Intent(this, com.boothmitra.pro.survey.NeutralSurveyActivity.class);
intent.putExtra("workspace_id", workspaceId); // A, B or C only
intent.putExtra("can_configure", canConfigureSurveyPreview);
intent.putExtra("can_answer", canSubmitSurveyPreview);
startActivity(intent);
```
Capability extras default false; these are UI preview controls, **not actual
authentication**. The caller must check workspace permission independently.
No manifest permissions or Gradle dependencies are added.

The Admin builder enables/disables trusted fixed public-facility questions,
edits the subset of trusted fixed answer choices, switches single/multiple
choice, and sets required/optional. Arbitrary question/choice text, personal
demographics, respondent identity, contacts, political preferences, voting
status and GPS/household data are excluded. The optional site location request
is not implemented: the only scope is public/demo workspace A/B/C, no exact
site or individual coordinates. Explicit consent checkbox is required before
saving a response. Independent database `booth_pro_neutral_survey_v1.db`
contains immutable form revisions and anonymous choice responses (no response
timestamp, name, contact or operator ID), joined by FK workspace + form
revision. Old revisions are readable, and responses are aggregated by
workspace/revision. New saves append instead of replacing. No legacy voter
data or sync queues are accessed, migrated, exported, uploaded or deleted.

Local tests: Java source launcher model checks (17), Python SQLite fixture tests
(2). JUnit tests included; Android gradle/phone UI not tested separately here.
Run from package directory: `java docs/TestNeutralSurvey.java .` and
`python docs/test_survey_schema.py`. No cloud sync or live authorization;
process recreation discards unsaved form draft.
