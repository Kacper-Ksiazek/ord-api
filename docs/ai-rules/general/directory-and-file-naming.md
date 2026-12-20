# Directory and file naming

Directory (package) names are lower `snake_case` — multi-word segments use underscores (`bank_group`, `ai_provider_usage`, `word_progress`, `word_details`, `ai_message_tips`). Kotlin file names are `PascalCase` and match the single top-level type they declare (`WordEntity.kt`, `ConversationCRUDFacade.kt`). Never use camelCase or kebab-case for directories, and never use snake_case for `.kt` file names.

## Good

```text
features/bank_group/                        # snake_case package
└── model/
    ├── BankGroupEntity.kt                  # PascalCase file = type name
    ├── BankGroupDTO.kt
    └── BankGroupMapper.kt
```

## Bad

```text
features/bankGroup/                          # camelCase directory
└── model/
    ├── bank_group_entity.kt                 # snake_case file name
    └── BankGroupDto_Type.kt                 # name doesn't match the declared type
```
