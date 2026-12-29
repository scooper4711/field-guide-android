package io.github.scooper4711.fieldguide.catalog

/**
 * A few entries of both systems, written the way the importer writes them: enough to browse, search, filter and
 * follow links in a build without Field Guide's import. The words are made up; none are Paizo's.
 */
object SampleEntries {
    const val FIREBALL = "sample.spells.fireball"
    const val SPARK = "sample.spells.spark"
    const val FRIGHTENED = "sample.conditions.frightened"
    const val WYVERN = "sample.bestiary.wyvern"
    const val FIGHTER = "sample.classes.fighter"
    const val EMBER = "sample.deities.ember"
    const val LANTERN = "sample.equipment.lantern"
    const val COVER = "sample.gmScreen.cover"
    const val LASER = "sample.starfinder.spells.laser"

    val traits = listOf(
        SampleTrait("fire", "Fire", page("Fire", "Trait", "<p>Effects with this trait burn.</p>")),
        SampleTrait("tech", "Tech", page("Tech", "Trait", "<p>Made with technology.</p>"), system = "sf2e"),
    )

    val all = listOf(
        SampleEntry(
            FIREBALL, "spells", "Fireball", level = 3, subtitle = "Spell 3", image = "rexard/sample.png",
            facets = """{"traits":["Fire","Manipulate"],"rarity":["Common"],"tradition":["Arcane","Primal"],
                |"source":["Sample Core"],"rank":["3"],"spellKind":["Spell"]}""".trimMargin(),
            html = page("Fireball", "Spell 3", """<div class="traits"><a class="trait" href="trait:fire">Fire</a></div>
                |<section class="description"><p>A roaring blast. The target is
                |<a href="entry:$FRIGHTENED">Frightened 1</a>. See also <a href="entry:$SPARK">Spark</a>.</p>
                |</section>""".trimMargin(), image = "rexard/sample.png"),
            text = "A roaring blast. The target is Frightened 1.",
        ),
        SampleEntry(
            SPARK, "spells", "Spark", level = 1, subtitle = "Cantrip 1", image = "rexard/sample.png",
            facets = """{"traits":["Cantrip","Fire"],"rarity":["Uncommon"],"tradition":["Arcane"],
                |"source":["Sample Core"],"rank":["1"],"spellKind":["Cantrip"]}""".trimMargin(),
            html = page("Spark", "Cantrip 1", "<p>A small flame leaps from your hand.</p>"),
            text = "A small flame leaps from your hand.",
        ),
        SampleEntry(
            FRIGHTENED, "conditions", "Frightened", subtitle = "Condition", image = "rexard/sample.png",
            facets = """{"source":["Sample Core"]}""",
            html = page("Frightened", "Condition", "<p>You are gripped by fear.</p>"),
            text = "You are gripped by fear.",
        ),
        SampleEntry(
            WYVERN, "bestiary", "Wyvern", level = 6, subtitle = "Creature 6", image = "creature/pf2e/Wyvern",
            facets = """{"traits":["Dragon"],"rarity":["Common"],"size":["Large"],"source":["Sample Monsters"]}""",
            html = page("Wyvern", "Creature 6", """<p><strong>AC</strong> 24</p><hr>
                |<section class="description"><p>Wyverns hunt from high crags.</p></section>""".trimMargin()),
            text = "AC 24. Wyverns hunt from high crags.",
        ),
        SampleEntry(
            FIGHTER, "classes", "Fighter", subtitle = "Class", image = "rexard/sample.png",
            facets = """{"source":["Sample Core"]}""",
            html = page("Fighter", "Class", "<p>Fighting is your trade.</p>"),
            details = """<h2 id="key-attribute">Key Attribute</h2><p>Strength or Dexterity.</p>""" +
                EntryPage.LORE_MARKER,
            text = "Fighting is your trade.",
        ),
        SampleEntry(
            EMBER, "deities", "Ember", subtitle = "Deity", image = "rexard/sample.png",
            facets = """{"source":["Sample Gods"]}""",
            html = page("Ember", "Deity", """<p><strong>Edicts</strong> keep the hearth lit</p><hr>
                |<section class="description"><p>Ember is the last coal of the first fire.</p></section>"""
                .trimMargin()),
            text = "Edicts: keep the hearth lit. Ember is the last coal of the first fire.",
        ),
        SampleEntry(
            LANTERN, "equipment", "Lantern", level = 0, subtitle = "Item 0",
            image = "item/pf2e/Lantern?fallback=rexard/sample.png",
            facets = """{"rarity":["Common"],"itemType":["Gear"],"source":["Sample Core"]}""",
            html = page("Lantern", "Item 0", "<p>Sheds light in a 30-foot radius.</p>"),
            text = "Sheds light in a 30-foot radius.",
        ),
        SampleEntry(
            COVER, "gmScreen", "Cover", subtitle = "Rule", image = "rexard/sample.png",
            facets = """{"section":["Combat"]}""", sortName = " 01 Cover",
            html = page("Cover", "Rule", "<p>Cover gives a bonus to AC.</p>"),
            text = "Cover gives a bonus to AC.",
        ),
        SampleEntry(
            LASER, "spells", "Laser", system = "sf2e", level = 1, subtitle = "Spell 1", image = "rexard/sample.png",
            facets = """{"traits":["Tech"],"rarity":["Common"],"source":["Sample Galaxy"]}""",
            html = page("Laser", "Spell 1", """<div class="traits"><a class="trait" href="trait:tech">Tech</a></div>
                |<p>A beam of light burns the target.</p>""".trimMargin()),
            text = "A beam of light burns the target.",
        ),
    )

    /** A page's body with the importer's heading. */
    private fun page(name: String, subtitle: String, body: String, image: String? = null): String {
        val art = image?.let { """<img class="art" src="fieldguide:///images/$it" alt="" onerror="this.remove()">""" }
        return """<header class="entry-header">${art.orEmpty()}<div><h1>$name</h1>""" +
            """<p class="subtitle">$subtitle</p></div></header>$body"""
    }
}
