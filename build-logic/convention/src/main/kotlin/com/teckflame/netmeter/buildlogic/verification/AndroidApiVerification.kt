package com.teckflame.netmeter.buildlogic.verification

import org.gradle.api.GradleException
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory

/**
 * RISK-041: Java APIs newer than the app's minSdk in pure-JVM modules.
 *
 * Android Lint's NewApi check never runs on a pure-JVM module (AGP lints each module on its own, and lint only
 * checks API levels in Android modules), so `LocalDate.ofInstant` (API 34) in `:core:domain` compiled, passed
 * JVM tests, and would have crashed on API 29-33. This check reads the compiled classes and looks up every
 * `java.*` and `javax.*` class, method and field they reference in the SDK's `api-versions.xml`, the same table
 * lint uses.
 */

/** An Android API level such as 34 or 36.1, as written in `api-versions.xml`. */
data class ApiLevel(val major: Int, val minor: Int = 0) : Comparable<ApiLevel> {
    override fun compareTo(other: ApiLevel): Int = compareValuesBy(this, other, ApiLevel::major, ApiLevel::minor)

    override fun toString(): String = if (minor == 0) "$major" else "$major.$minor"

    companion object {
        val FIRST = ApiLevel(1)

        fun parse(text: String): ApiLevel {
            val parts = text.trim().split('.')
            return ApiLevel(parts[0].toInt(), parts.getOrNull(1)?.toInt() ?: 0)
        }
    }
}

/** A supertype edge (`<extends>` or `<implements>`); [since] is null when it is as old as the class. */
data class ApiSuper(val name: String, val since: ApiLevel?, val removed: ApiLevel?)

/** A method (name plus descriptor) or field (name) of an [ApiClass]; [since] is null when as old as the class. */
data class ApiMember(val since: ApiLevel?, val removed: ApiLevel?)

data class ApiClass(
    val name: String,
    val since: ApiLevel,
    val removed: ApiLevel?,
    val supers: List<ApiSuper>,
    val methods: Map<String, ApiMember>,
    val fields: Map<String, ApiMember>,
)

/** What a reference needs: the API level it was added in, and the level it was removed in, if any. */
data class ApiRequirement(val since: ApiLevel, val removed: ApiLevel?)

/** The Android API as described by `platforms/android-<compileSdk>/data/api-versions.xml`. */
class AndroidApiDatabase(private val classes: Map<String, ApiClass>) {
    val size: Int get() = classes.size

    fun hasClass(name: String): Boolean = name in classes

    fun classRequirement(name: String): ApiRequirement? =
        classes[name]?.let { ApiRequirement(it.since, it.removed) }

    /** The method [nameAndDescriptor] on [owner] or inherited from its supertypes; null if Android has none. */
    fun methodRequirement(owner: String, nameAndDescriptor: String): ApiRequirement? =
        memberRequirement(owner, mutableSetOf()) { it.methods[nameAndDescriptor] }

    /** The field [name] on [owner] or inherited from its supertypes; null if Android has none. */
    fun fieldRequirement(owner: String, name: String): ApiRequirement? =
        memberRequirement(owner, mutableSetOf()) { it.fields[name] }

    /**
     * Looks the member up on [owner], then through its supertypes, the way `api-versions.xml` lists them: a
     * member inherited through a supertype is available from the latest of the owner, the supertype edge and
     * the member. Of several paths, the one with the lowest level counts.
     */
    private fun memberRequirement(
        owner: String,
        visiting: MutableSet<String>,
        lookup: (ApiClass) -> ApiMember?,
    ): ApiRequirement? {
        val cls = classes[owner] ?: return null
        if (!visiting.add(owner)) return null
        try {
            lookup(cls)?.let { member ->
                return ApiRequirement(
                    since = maxOf(cls.since, member.since ?: cls.since),
                    removed = member.removed ?: cls.removed,
                )
            }
            return cls.supers
                .filter { it.removed == null }
                .mapNotNull { edge ->
                    memberRequirement(edge.name, visiting, lookup)?.let { inherited ->
                        ApiRequirement(
                            since = maxOf(cls.since, edge.since ?: cls.since, inherited.since),
                            removed = cls.removed ?: inherited.removed,
                        )
                    }
                }
                .minByOrNull { it.since }
        } finally {
            visiting.remove(owner)
        }
    }

    companion object {
        fun parse(input: InputStream): AndroidApiDatabase {
            val factory = SAXParserFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            val handler = ApiVersionsHandler()
            factory.newSAXParser().parse(input, handler)
            return AndroidApiDatabase(handler.classes)
        }
    }
}

private class ApiVersionsHandler : DefaultHandler() {
    val classes = mutableMapOf<String, ApiClass>()
    private var current: ApiClass? = null
    private val supers = mutableListOf<ApiSuper>()
    private val methods = mutableMapOf<String, ApiMember>()
    private val fields = mutableMapOf<String, ApiMember>()

    override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
        val name = attributes.getValue("name")
        val since = attributes.getValue("since")?.let(ApiLevel::parse)
        val removed = attributes.getValue("removed")?.let(ApiLevel::parse)
        when (qName) {
            "class" -> {
                current = ApiClass(name, since ?: ApiLevel.FIRST, removed, emptyList(), emptyMap(), emptyMap())
                supers.clear()
                methods.clear()
                fields.clear()
            }
            "extends", "implements" -> supers += ApiSuper(name, since, removed)
            "method" -> methods[name] = ApiMember(since, removed)
            "field" -> fields[name] = ApiMember(since, removed)
        }
    }

    override fun endElement(uri: String?, localName: String?, qName: String) {
        if (qName != "class") return
        val cls = current ?: return
        classes[cls.name] = cls.copy(supers = supers.toList(), methods = methods.toMap(), fields = fields.toMap())
        current = null
    }
}

/**
 * Reads the SDK's `api-versions.xml`. Fails the build with a clear message if [file] is missing, unreadable or not
 * an API table, so the check never passes silently.
 */
fun loadAndroidApiDatabase(file: File?): AndroidApiDatabase {
    if (file == null || !file.isFile) {
        throw GradleException(
            "Android API level check (RISK-041): the SDK's api-versions.xml was not found" +
                (file?.let { " at ${it.path}" } ?: " (no android.jar in the compile SDK)") +
                ". It comes with the Android SDK platform for compileSdk " +
                "(platforms/android-<compileSdk>/data/api-versions.xml). Install or repair that platform.",
        )
    }
    @Suppress("TooGenericExceptionCaught") // any parser failure must stop the build, with the file named
    val api = try {
        file.inputStream().buffered().use { AndroidApiDatabase.parse(it) }
    } catch (e: Exception) {
        throw GradleException("Android API level check (RISK-041): could not read ${file.path}: ${e.message}", e)
    }
    if (!api.hasClass("java/lang/Object")) {
        throw GradleException(
            "Android API level check (RISK-041): ${file.path} has no java.lang.Object, so it is not a usable API table.",
        )
    }
    return api
}

/**
 * A field or method reference from a class file's constant pool. [isMethodHandle]: a method handle constant points
 * to it, as for the bootstrap method of an `invokedynamic`.
 */
data class MemberReference(
    val owner: String,
    val name: String,
    val descriptor: String,
    val isMethod: Boolean,
    val isMethodHandle: Boolean = false,
)

/** The classes and members a class file refers to (its constant pool), in internal form (`java/time/LocalDate`). */
data class ClassFileReferences(val classes: Set<String>, val members: Set<MemberReference>)

private const val CLASS_FILE_MAGIC = 0xCAFEBABE.toInt()
private const val TAG_UTF8 = 1
private const val TAG_INTEGER = 3
private const val TAG_FLOAT = 4
private const val TAG_LONG = 5
private const val TAG_DOUBLE = 6
private const val TAG_CLASS = 7
private const val TAG_STRING = 8
private const val TAG_FIELD_REF = 9
private const val TAG_METHOD_REF = 10
private const val TAG_INTERFACE_METHOD_REF = 11
private const val TAG_NAME_AND_TYPE = 12
private const val TAG_METHOD_HANDLE = 15
private const val TAG_METHOD_TYPE = 16
private const val TAG_DYNAMIC = 17
private const val TAG_INVOKE_DYNAMIC = 18
private const val TAG_MODULE = 19
private const val TAG_PACKAGE = 20

/**
 * Reads the constant pool of one class file (JVM spec §4.4). Every class, field and method the code uses is a
 * constant there, including those reached through lambdas and `invokedynamic` bootstrap methods.
 */
fun readClassFileReferences(bytes: ByteArray): ClassFileReferences {
    val input = DataInputStream(ByteArrayInputStream(bytes))
    require(input.readInt() == CLASS_FILE_MAGIC) { "not a class file" }
    input.readUnsignedShort() // minor version
    input.readUnsignedShort() // major version
    val count = input.readUnsignedShort()
    val utf8 = arrayOfNulls<String>(count)
    val classIndex = IntArray(count)
    val pairs = arrayOfNulls<IntArray>(count) // member refs: class, name-and-type; name-and-type: name, descriptor
    val tags = IntArray(count)
    val methodTypes = mutableListOf<Int>()
    val handleTargets = mutableSetOf<Int>()
    var i = 1
    while (i < count) {
        val tag = input.readUnsignedByte()
        tags[i] = tag
        when (tag) {
            TAG_UTF8 -> utf8[i] = input.readUTF()
            TAG_INTEGER, TAG_FLOAT -> input.readInt()
            TAG_LONG, TAG_DOUBLE -> {
                input.readLong()
                i++ // takes two entries
            }
            TAG_CLASS -> classIndex[i] = input.readUnsignedShort()
            TAG_STRING, TAG_MODULE, TAG_PACKAGE -> input.readUnsignedShort()
            TAG_METHOD_TYPE -> methodTypes += input.readUnsignedShort()
            TAG_FIELD_REF, TAG_METHOD_REF, TAG_INTERFACE_METHOD_REF, TAG_NAME_AND_TYPE ->
                pairs[i] = intArrayOf(input.readUnsignedShort(), input.readUnsignedShort())
            TAG_DYNAMIC, TAG_INVOKE_DYNAMIC -> {
                input.readUnsignedShort()
                input.readUnsignedShort()
            }
            TAG_METHOD_HANDLE -> {
                input.readUnsignedByte()
                handleTargets += input.readUnsignedShort()
            }
            else -> error("unknown constant pool tag $tag at entry $i")
        }
        i++
    }
    val classes = mutableSetOf<String>()
    val members = mutableSetOf<MemberReference>()
    for (index in 1 until count) {
        when (tags[index]) {
            TAG_CLASS -> classes += classTypes(requireNotNull(utf8[classIndex[index]]))
            TAG_FIELD_REF, TAG_METHOD_REF, TAG_INTERFACE_METHOD_REF -> {
                val (classRef, nameAndType) = requireNotNull(pairs[index])
                val (nameRef, descriptorRef) = requireNotNull(pairs[nameAndType])
                val owner = requireNotNull(utf8[classIndex[classRef]])
                val descriptor = requireNotNull(utf8[descriptorRef])
                classes += descriptorTypes(descriptor)
                if (!owner.startsWith("[")) {
                    members += MemberReference(
                        owner = owner,
                        name = requireNotNull(utf8[nameRef]),
                        descriptor = descriptor,
                        isMethod = tags[index] != TAG_FIELD_REF,
                        isMethodHandle = index in handleTargets,
                    )
                }
            }
        }
    }
    methodTypes.forEach { classes += descriptorTypes(requireNotNull(utf8[it])) }
    return ClassFileReferences(classes, members)
}

/** A class constant names a class (`java/time/LocalDate`) or an array type (`[Ljava/time/LocalDate;`). */
private fun classTypes(name: String): Set<String> = if (name.startsWith("[")) descriptorTypes(name) else setOf(name)

private val DESCRIPTOR_CLASS = Regex("L([^;]+);")

/** The class names in a field or method descriptor. */
internal fun descriptorTypes(descriptor: String): Set<String> =
    DESCRIPTOR_CLASS.findAll(descriptor).map { it.groupValues[1] }.toSet()

/**
 * `invokedynamic` bootstrap methods that D8 always rewrites when it converts the classes to dex: Kotlin and Java
 * lambdas and string concatenation (JVM target 9+). They are not in Android's API and are never called on the
 * device. Skipped only when referenced through a method handle (a bootstrap); a direct call is still checked.
 */
private val D8_DESUGARED_BOOTSTRAPS = mapOf(
    "java/lang/invoke/LambdaMetafactory" to setOf("metafactory", "altMetafactory"),
    "java/lang/invoke/StringConcatFactory" to setOf("makeConcat", "makeConcatWithConstants"),
)

private fun MemberReference.isDesugaredBootstrap(): Boolean =
    isMethod && isMethodHandle && D8_DESUGARED_BOOTSTRAPS[owner]?.contains(name) == true

private fun isPlatformName(name: String): Boolean = name.startsWith("java/") || name.startsWith("javax/")

/**
 * The `java.*` and `javax.*` references in one class file that need an API level above [minSdk], were removed
 * from Android, or do not exist in Android at all. A `javax.*` class that Android does not have but a library on
 * the app's runtime classpath provides ([isLibraryClass], for example `javax.inject`) is shipped in the APK and
 * not checked. [location] names the class file in the message.
 */
fun findApiViolations(
    location: String,
    references: ClassFileReferences,
    api: AndroidApiDatabase,
    minSdk: ApiLevel,
    isLibraryClass: (String) -> Boolean,
): List<String> {
    val violations = mutableListOf<String>()
    fun check(what: String, requirement: ApiRequirement?) {
        when {
            requirement == null ->
                violations += "$what is not in the Android API (minSdk $minSdk), in $location"
            requirement.removed != null ->
                violations += "$what was removed from Android in API ${requirement.removed}, in $location"
            requirement.since > minSdk ->
                violations += "$what needs API ${requirement.since} (minSdk $minSdk), in $location"
        }
    }
    val (desugared, used) = references.members.partition { it.isDesugaredBootstrap() }
    val desugaredOnly = desugared.map { it.owner }.toSet() - used.map { it.owner }.toSet()
    val checkedOwners = references.classes.filter {
        isPlatformName(it) && it !in desugaredOnly && !(isLibraryClass(it) && !api.hasClass(it))
    }
    checkedOwners.sorted().forEach { check("class ${it.replace('/', '.')}", api.classRequirement(it)) }
    used
        .filter { isPlatformName(it.owner) && api.hasClass(it.owner) }
        .sortedWith(compareBy({ it.owner }, { it.name }, { it.descriptor }))
        .forEach { ref ->
            val owner = ref.owner.replace('/', '.')
            if (ref.isMethod) {
                check("method $owner.${ref.name}${ref.descriptor}", api.methodRequirement(ref.owner, ref.name + ref.descriptor))
            } else {
                check("field $owner.${ref.name}", api.fieldRequirement(ref.owner, ref.name))
            }
        }
    return violations
}
