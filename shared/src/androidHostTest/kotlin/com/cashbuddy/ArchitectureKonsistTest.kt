// NO-NETWORK
package com.cashbuddy

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.imports
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import kotlin.test.Test

/**
 * Architecture and non-negotiable guardrails enforced via Konsist.
 * Mirrors the rules in AGENTS.md with zero false positives.
 */
class ArchitectureKonsistTest {
    private val sharedMainScope by lazy {
        Konsist.scopeFromDirectory("shared/src/commonMain/kotlin")
    }

    private val forbiddenNetworkPrefixes = listOf(
        "java.net.",
        "javax.net.",
        "okhttp3.",
        "retrofit2.",
        "io.ktor.",
        "android.webkit."
    )

    @Test
    fun noNetworkImportsInSharedMain() {
        sharedMainScope.files.assertFalse(
            additionalMessage = "CashBuddy is strictly offline — network imports are forbidden."
        ) { file ->
            file.imports.any { imp ->
                forbiddenNetworkPrefixes.any { prefix -> imp.name.startsWith(prefix) }
            }
        }
    }

    @Test
    fun domainLayerDoesNotDependOnDataOrPresentation() {
        sharedMainScope.files
            .filter { it.packagee?.name?.startsWith("com.cashbuddy.domain") == true }
            .assertFalse(
                additionalMessage = "Domain layer must not depend on data or presentation layers."
            ) { file ->
                file.imports.any { imp ->
                    imp.name.startsWith("com.cashbuddy.data.") ||
                        imp.name.startsWith("com.cashbuddy.presentation.")
                }
            }
    }

    @Test
    fun repositoryImplementationsLiveInDataRepositoryPackage() {
        sharedMainScope
            .classes()
            .withNameEndingWith("RepositoryImpl")
            .assertTrue(
                additionalMessage = "*RepositoryImpl classes must reside in com.cashbuddy.data.repository."
            ) { cls ->
                cls.resideInPackage("..data.repository..")
            }
    }

    @Test
    fun useCasesLiveInDomainUseCasePackage() {
        sharedMainScope
            .classes()
            .withNameEndingWith("UseCase")
            .assertTrue(
                additionalMessage = "*UseCase classes must reside in com.cashbuddy.domain.usecase."
            ) { cls ->
                cls.resideInPackage("..domain.usecase..")
            }
    }

    @Test
    fun viewModelsLiveInPresentationPackage() {
        sharedMainScope
            .classes()
            .withNameEndingWith("ViewModel")
            .assertTrue(
                additionalMessage = "*ViewModel classes must reside in com.cashbuddy.presentation."
            ) { cls ->
                cls.resideInPackage("..presentation..")
            }
    }

    @Test
    fun noGlobalScopeUsageInSharedMain() {
        sharedMainScope.files.assertFalse(
            additionalMessage = "Avoid GlobalScope; use structured coroutine scopes."
        ) { file ->
            file.text.contains("GlobalScope")
        }
    }
}
