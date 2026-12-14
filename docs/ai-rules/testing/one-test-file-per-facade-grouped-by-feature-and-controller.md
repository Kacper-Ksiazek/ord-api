# One test file per facade, grouped by feature and controller

Controller tests stay end-to-end over HTTP, but their layout follows the facades. Under `src/test/kotlin/com/ord/controllers/` group tests by **feature**, then by **controller** (one folder each, named after the controller in snake_case without the `Controller` suffix). Every facade gets its own `Test<Facade>.kt` in its controller's folder, so a controller with three facades has three test files. A controller without a facade keeps `Test<Controller>.kt`.

When a facade is large, or its tests are dominated by slow OpenAI calls, split it further into `Test<Facade><Suffix>.kt` (for example `TestOngoingConversationFacadeLearningTips`). Each split is a top-level class, so JUnit runs the pieces in parallel (`junit.jupiter.execution.parallel.mode.classes.default=concurrent`); one huge class would become the critical path. Share setup through an abstract `*TestBase` in the same folder and keep the Spring context configuration identical across the split classes so no extra context starts.

## Good

```
controllers/
  words/
    word_crud/
      WordCRUDTestBase.kt
      TestWordCRUDFacade.kt                 // WordCRUDFacade
      TestWordBankManagementFacade.kt       // WordBankManagementFacade
      TestWordPropertyToggleFacade.kt       // WordPropertyToggleFacade
    word_ai/
      WordAITestBase.kt
      TestWordAIFacadeSuggestVocabulary.kt  // large AI facade, split per endpoint
      TestWordAIFacadeGenerateManual.kt
```

## Bad

```
controllers/words/TestWordCRUDController.kt   // one 2600-line class covering three facades
controllers/words/TestWordList.kt             // flat, not under feature/controller folders
```
