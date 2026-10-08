package com.teckflame.netmeter.buildlogic.verification

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.tools.ToolProvider

/**
 * Fixture tests for the Android API level check of pure-JVM modules (RISK-041). The Java files in
 * `android-api/forbidden/` use a Java API that Android lacks at API 29 and must fail with the API, the level it
 * needs and the class file named; the files in `android-api/allowed/` use only APIs Android has at 29 (including
 * members Android lists on a supertype, lambdas and string concatenation) and must pass. `android-api/api-versions.xml`
 * holds entries copied unchanged from the SDK's table.
 */
class AndroidApiVerificationTest {
    companion object {
        private val minSdk = ApiLevel(29)
        private lateinit var classes: File
        private lateinit var api: AndroidApiDatabase

        @BeforeClass
        @JvmStatic
        fun compileFixtures() {
            val sources = File(requireNotNull(AndroidApiVerificationTest::class.java.getResource("/android-api")).toURI())
            api = loadAndroidApiDatabase(File(sources, "api-versions.xml"))
            classes = Files.createTempDirectory("android-api-fixtures").toFile()
            val compiler = requireNotNull(ToolProvider.getSystemJavaCompiler()) { "The tests need a JDK (javac)." }
            val files = sources.walkTopDown().filter { it.extension == "java" }.map { it.path }.toList()
            val result = compiler.run(null, null, null, "--release", "21", "-d", classes.path, *files.toTypedArray())
            check(result == 0) { "Fixture compilation failed" }
        }
    }

    private fun violations(className: String, isLibraryClass: (String) -> Boolean = { false }): List<String> {
        val references = readClassFileReferences(File(classes, "$className.class").readBytes())
        val result = findApiViolations("$className.class", references, api, minSdk, isLibraryClass)
        println("[$className] ${if (result.isEmpty()) "OK" else result.joinToString(prefix = "FAIL: ", separator = " | ")}")
        return result
    }

    @Test
    fun localDateOfInstantFails() {
        assertEquals(
            listOf(
                "method java.time.LocalDate.ofInstant(Ljava/time/Instant;Ljava/time/ZoneId;)Ljava/time/LocalDate; " +
                    "needs API 34 (minSdk 29), in fixture/UsesOfInstant.class",
            ),
            violations("fixture/UsesOfInstant"),
        )
    }

    @Test
    fun newerFieldFails() {
        assertEquals(
            listOf("field java.time.LocalDate.EPOCH needs API 34 (minSdk 29), in fixture/UsesEpochField.class"),
            violations("fixture/UsesEpochField"),
        )
    }

    /** Compiled against ArrayList; Android has removeFirst() only through List → SequencedCollection (API 35). */
    @Test
    fun memberInheritedThroughANewerInterfaceFails() {
        assertEquals(
            listOf(
                "method java.util.ArrayList.removeFirst()Ljava/lang/Object; needs API 35 (minSdk 29), " +
                    "in fixture/UsesInheritedRemoveFirst.class",
            ),
            violations("fixture/UsesInheritedRemoveFirst"),
        )
    }

    @Test
    fun classAndroidDoesNotHaveFails() {
        assertEquals(
            listOf("class java.net.http.HttpClient is not in the Android API (minSdk 29), in fixture/UsesNonAndroidClass.class"),
            violations("fixture/UsesNonAndroidClass"),
        )
    }

    /** isAfter (on ChronoLocalDate), stream() (on Collection), a lambda and string concatenation: no false alarm. */
    @Test
    fun inheritedMembersLambdasAndStringConcatenationPass() {
        val references = readClassFileReferences(File(classes, "fixture/UsesOldApis.class").readBytes())
        assertTrue(
            "the fixture must really use a lambda and string concatenation bootstrap",
            references.members.any { it.owner == "java/lang/invoke/LambdaMetafactory" && it.isMethodHandle } &&
                references.members.any { it.owner == "java/lang/invoke/StringConcatFactory" && it.isMethodHandle },
        )
        assertEquals(emptyList<String>(), violations("fixture/UsesOldApis"))
    }

    @Test
    fun javaxClassFromALibraryPassesButNotWithoutTheLibrary() {
        assertEquals(emptyList<String>(), violations("fixture/UsesLibraryJavax") { it == "javax/inject/Provider" })
        assertEquals(
            listOf("class javax.inject.Provider is not in the Android API (minSdk 29), in fixture/UsesLibraryJavax.class"),
            violations("fixture/UsesLibraryJavax"),
        )
    }

    @Test
    fun removedMemberFails() {
        val table = AndroidApiDatabase.parse(
            """
            <api version="4">
                <class name="java/lang/Object" since="1"><method name="&lt;init>()V"/></class>
                <class name="java/lang/Legacy" since="1">
                    <extends name="java/lang/Object"/>
                    <method name="old()V" removed="11"/>
                </class>
            </api>
            """.trimIndent().byteInputStream(),
        )
        val references = ClassFileReferences(
            classes = setOf("java/lang/Legacy"),
            members = setOf(MemberReference("java/lang/Legacy", "old", "()V", isMethod = true)),
        )
        assertEquals(
            listOf("method java.lang.Legacy.old()V was removed from Android in API 11, in Legacy.class"),
            findApiViolations("Legacy.class", references, table, minSdk) { false },
        )
    }

    @Test
    fun apiLevelsWithMinorVersionsCompare() {
        assertTrue(ApiLevel.parse("36.1") > ApiLevel.parse("36"))
        assertTrue(ApiLevel.parse("37.0") > ApiLevel.parse("36.1"))
        assertEquals("36.1", ApiLevel.parse("36.1").toString())
        assertEquals("37", ApiLevel.parse("37.0").toString())
    }

    @Test
    fun missingApiTableFailsTheBuild() {
        val missing = File(classes, "no-such/api-versions.xml")
        val error = runCatching { loadAndroidApiDatabase(missing) }.exceptionOrNull()
        assertTrue(error is GradleException)
        assertTrue(error!!.message!!, error.message!!.contains("api-versions.xml was not found at ${missing.path}"))

        val none = runCatching { loadAndroidApiDatabase(null) }.exceptionOrNull()
        assertTrue(none!!.message!!, none.message!!.contains("no android.jar in the compile SDK"))
    }

    @Test
    fun unreadableOrWrongApiTableFailsTheBuild() {
        val broken = File(classes, "broken.xml").apply { writeText("<api version=\"4\"><class name=") }
        val error = runCatching { loadAndroidApiDatabase(broken) }.exceptionOrNull()
        assertTrue(error!!.message!!, error is GradleException && error.message!!.contains("could not read"))

        val empty = File(classes, "empty.xml").apply { writeText("<api version=\"4\"></api>") }
        val noObject = runCatching { loadAndroidApiDatabase(empty) }.exceptionOrNull()
        assertTrue(noObject!!.message!!, noObject.message!!.contains("not a usable API table"))
    }
}
