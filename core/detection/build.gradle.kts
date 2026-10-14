plugins {
    alias(libs.plugins.netmeter.jvm.library)
}

// V0.7 (OD-066, ADR-0017): the detection engine. Pure Kotlin/JVM; depends only on :core:domain, whose Finding model,
// evidence types, and ports its rules implement. Only :app wires it into production code (module-graph gate).
dependencies {
    api(project(":core:domain"))

    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// V0.7 TC-V07-001: RuleOutputSnapshotTest records its snapshot only with -Pnetmeter.recordSnapshot=true (never in CI);
// without it the test only compares with the committed record. V0.7 step 8: CorrelationOutputSnapshotTest has its own
// record and its own switch, -Pnetmeter.recordCorrelationSnapshot=true, so recording one never rewrites the other.
// V0.9 step 5: BaselineOutputSnapshotTest likewise, with -Pnetmeter.recordBaselineSnapshot=true.
tasks.withType<Test>().configureEach {
    listOf(
        "netmeter.recordSnapshot",
        "netmeter.recordCorrelationSnapshot",
        "netmeter.recordBaselineSnapshot",
    ).forEach { name ->
        providers.gradleProperty(name).orNull?.let { systemProperty(name, it) }
    }
    // V0.7 step 13b: RuleCatalogueTest reads the rule catalogue from docs at run time; declared so an edit re-runs it.
    inputs.file(rootProject.file("docs/03-architecture/detection-rules.md"))
        .withPropertyName("ruleCatalogue").withPathSensitivity(PathSensitivity.RELATIVE)
    // V0.9 step 5: the B-01 record, declared so an edit re-runs the test (it is also on the test classpath).
    inputs.files("src/test/resources/snapshot/baseline-outputs.txt")
        .withPropertyName("baselineRecord").withPathSensitivity(PathSensitivity.RELATIVE)
}
