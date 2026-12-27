package com.ord.shared.prompts

import java.io.FileNotFoundException

fun List<String>.toParamString(tabulated: Boolean = false): String {
    if (tabulated) {
        return this.joinToString(separator = "\n") { "- $it" }
    }

    return this.joinToString(separator = ", ", prefix = "[", postfix = "]")
}

object PromptCache {
    private val cache: Map<AvailablePrompts, String> = loadAllPrompts()

    private fun loadAllPrompts(): Map<AvailablePrompts, String> {
        return AvailablePrompts.entries.associateWith { promptVariant ->
            val resourcePath = "prompts/${promptVariant.resourcePath}"
            try {
                val resourceStream = PromptCache::class.java.classLoader.getResourceAsStream(resourcePath)
                    ?: throw FileNotFoundException("Resource not found: $resourcePath")

                resourceStream.bufferedReader().use { it.readText() }
            } catch (e: FileNotFoundException) {
                throw Exception("Failed to load prompt file: $resourcePath", e)
            } catch (e: Exception) {
                throw Exception("An error occurred while loading prompt file: $resourcePath", e)
            }
        }
    }

    fun loadPromptTemplate(variant: AvailablePrompts): String {
        return cache[variant] ?: throw IllegalStateException("Prompt not found in cache: $variant")
    }
}

private val PLACEHOLDER = Regex("""\{\{(.*?)}}""")

class Prompt(
    val variant: AvailablePrompts,
    params: Map<String, String> = mapOf()
) {
    private val finalPromptContent: String
    override fun toString(): String = finalPromptContent

    init {
        try {
            val template = PromptCache.loadPromptTemplate(variant)
            val missingParams = PLACEHOLDER.findAll(template)
                .map { it.groupValues[1] }
                .filterNot { it in params }
                .distinct()
                .toList()

            if (missingParams.isNotEmpty()) {
                throw Exception("Missing prompt params: ${missingParams.joinToString(", ")}")
            }

            // One pass over the template: "{{...}}" inside a value is user text, not a placeholder.
            finalPromptContent = PLACEHOLDER.replace(template) { params.getValue(it.groupValues[1]) }
        } catch (e: Exception) {
            throw Exception(e.message ?: "An error occurred while processing the prompt", e)
        }
    }
}