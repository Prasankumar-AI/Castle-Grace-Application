package com.example.data

data class BibleBook(
    val name: String,
    val description: String,
    val category: String, // "Old Testament", "New Testament"
    val chapters: List<BibleChapter>
)

data class BibleChapter(
    val chapterNumber: Int,
    val verses: List<BibleVerse>
)

data class BibleVerse(
    val verseNumber: Int,
    val text: String
)

object OfflineBible {
    val books: List<BibleBook> = listOf(
        BibleBook(
            name = "Genesis",
            description = "The Book of Beginnings, detailing creation and covenants.",
            category = "Old Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 1,
                    verses = listOf(
                        BibleVerse(1, "In the beginning God created the heaven and the earth."),
                        BibleVerse(2, "And the earth was without form, and void; and darkness was upon the face of the deep. And the Spirit of God moved upon the face of the waters."),
                        BibleVerse(3, "And God said, Let there be light: and there was light."),
                        BibleVerse(4, "And God saw the light, that it was good: and God divided the light from the darkness."),
                        BibleVerse(5, "And God called the light Day, and the darkness he called Night. And the evening and the morning were the first day."),
                        BibleVerse(6, "And God said, Let there be a firmament in the midst of the waters, and let it divide the waters from the waters."),
                        BibleVerse(7, "And God made the firmament, and divided the waters which were under the firmament from the waters which were above the firmament: and it was so."),
                        BibleVerse(8, "And God called the firmament Heaven. And the evening and the morning were the second day."),
                        BibleVerse(9, "And God said, Let the waters under the heaven be gathered together unto one place, and let the dry land appear: and it was so."),
                        BibleVerse(10, "And God called the dry land Earth; and the gathering together of the waters called he Seas: and God saw that it was good."),
                        BibleVerse(11, "And God said, Let the earth bring forth grass, the herb yielding seed, and the fruit tree yielding fruit after his kind, whose seed is in itself, upon the earth: and it was so."),
                        BibleVerse(12, "And the earth brought forth grass, and herb yielding seed after his kind, and the tree yielding fruit, whose seed was in itself, after his kind: and God saw that it was good.")
                    )
                )
            )
        ),
        BibleBook(
            name = "Psalms",
            description = "Sacred songs, prayers, and praises of hope and comfort.",
            category = "Old Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 23,
                    verses = listOf(
                        BibleVerse(1, "The Lord is my shepherd; I shall not want."),
                        BibleVerse(2, "He maketh me to lie down in green pastures: he leadeth me beside the still waters."),
                        BibleVerse(3, "He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake."),
                        BibleVerse(4, "Yea, though I walk through the valley of the shadow of death, I will fear no evil: for thou art with me; thy rod and thy staff they comfort me."),
                        BibleVerse(5, "Thou preparest a table before me in the presence of mine enemies: thou anointest my head with oil; my cup runneth over."),
                        BibleVerse(6, "Surely goodness and mercy shall follow me all the days of my life: and I will dwell in the house of the Lord for ever.")
                    )
                ),
                BibleChapter(
                    chapterNumber = 91,
                    verses = listOf(
                        BibleVerse(1, "He that dwelleth in the secret place of the most High shall abide under the shadow of the Almighty."),
                        BibleVerse(2, "I will say of the Lord, He is my refuge and my fortress: my God; in him will I trust."),
                        BibleVerse(3, "Surely he shall deliver thee from the snare of the fowler, and from the noisome pestilence."),
                        BibleVerse(4, "He shall cover thee with his feathers, and under his wings shalt thou trust: his truth shall be thy shield and buckler."),
                        BibleVerse(5, "Thou shalt not be afraid for the terror by night; nor for the arrow that flieth by day;"),
                        BibleVerse(11, "For he shall give his angels charge over thee, to keep thee in all thy ways."),
                        BibleVerse(12, "They shall bear thee up in their hands, lest thou dash thy foot against a stone.")
                    )
                ),
                BibleChapter(
                    chapterNumber = 121,
                    verses = listOf(
                        BibleVerse(1, "I will lift up mine eyes unto the hills, from whence cometh my help."),
                        BibleVerse(2, "My help cometh from the Lord, which made heaven and earth."),
                        BibleVerse(3, "He will not suffer thy foot to be moved: he that keepeth thee will not slumber."),
                        BibleVerse(4, "Behold, he that keepeth Israel shall neither slumber nor sleep."),
                        BibleVerse(5, "The Lord is thy keeper: the Lord is thy shade upon thy right hand."),
                        BibleVerse(6, "The sun shall not smite thee by day, nor the moon by night."),
                        BibleVerse(7, "The Lord shall preserve thee from all evil: he shall preserve thy soul."),
                        BibleVerse(8, "The Lord shall preserve thy going out and thy coming in from this time forth, and even for evermore.")
                    )
                )
            )
        ),
        BibleBook(
            name = "Proverbs",
            description = "Godly wisdom, understanding, and divine counsel.",
            category = "Old Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 3,
                    verses = listOf(
                        BibleVerse(5, "Trust in the Lord with all thine heart; and lean not unto thine own understanding."),
                        BibleVerse(6, "In all thy ways acknowledge him, and he shall direct thy paths."),
                        BibleVerse(7, "Be not wise in thine own eyes: fear the Lord, and depart from evil."),
                        BibleVerse(13, "Happy is the man that findeth wisdom, and the man that getteth understanding."),
                        BibleVerse(14, "For the merchandise of it is better than the merchandise of silver, and the gain thereof than fine gold.")
                    )
                )
            )
        ),
        BibleBook(
            name = "Matthew",
            description = "The gospel of the Messiah, including Jesus' teachings.",
            category = "New Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 5,
                    verses = listOf(
                        BibleVerse(3, "Blessed are the poor in spirit: for theirs is the kingdom of heaven."),
                        BibleVerse(4, "Blessed are they that mourn: for they shall be comforted."),
                        BibleVerse(5, "Blessed are the meek: for they shall inherit the earth."),
                        BibleVerse(6, "Blessed are they which do hunger and thirst after righteousness: for they shall be filled."),
                        BibleVerse(7, "Blessed are the merciful: for they shall obtain mercy."),
                        BibleVerse(8, "Blessed are the pure in heart: for they shall see God."),
                        BibleVerse(9, "Blessed are the peacemakers: for they shall be called the children of God."),
                        BibleVerse(14, "Ye are the light of the world. A city that is set on an hill cannot be hid.")
                    )
                ),
                BibleChapter(
                    chapterNumber = 6,
                    verses = listOf(
                        BibleVerse(9, "After this manner therefore pray ye: Our Father which art in heaven, Hallowed be thy name."),
                        BibleVerse(10, "Thy kingdom come. Thy will be done in earth, as it is in heaven."),
                        BibleVerse(11, "Give us this day our daily bread."),
                        BibleVerse(12, "And forgive us our debts, as we forgive our debtors."),
                        BibleVerse(13, "And lead us not into temptation, but deliver us from evil: For thine is the kingdom, and the power, and the glory, for ever. Amen."),
                        BibleVerse(25, "Therefore I say unto you, Take no thought for your life, what ye shall eat, or what ye shall drink; nor yet for your body, what ye shall put on. Is not the life more than meat, and the body than raiment?"),
                        BibleVerse(33, "But seek ye first the kingdom of God, and his righteousness; and all these things shall be added unto you.")
                    )
                )
            )
        ),
        BibleBook(
            name = "John",
            description = "The divinity and eternal love of God incarnate.",
            category = "New Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 1,
                    verses = listOf(
                        BibleVerse(1, "In the beginning was the Word, and the Word was with God, and the Word was God."),
                        BibleVerse(2, "The same was in the beginning with God."),
                        BibleVerse(3, "All things were made by him; and without him was not any thing made that was made."),
                        BibleVerse(4, "In him was life; and the life was the light of men."),
                        BibleVerse(5, "And the light shineth in darkness; and the darkness comprehended it not."),
                        BibleVerse(14, "And the Word was made flesh, and dwelt among us, (and we beheld his glory, the glory as of the only begotten of the Father,) full of grace and truth.")
                    )
                ),
                BibleChapter(
                    chapterNumber = 3,
                    verses = listOf(
                        BibleVerse(16, "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have eternal life."),
                        BibleVerse(17, "For God sent not his Son into the world to condemn the world; but that the world through him might be saved.")
                    )
                ),
                BibleChapter(
                    chapterNumber = 15,
                    verses = listOf(
                        BibleVerse(1, "I am the true vine, and my Father is the husbandman."),
                        BibleVerse(4, "Abide in me, and I in you. As the branch cannot bear fruit of itself, except it abide in the vine; no more can ye, except ye abide in me."),
                        BibleVerse(5, "I am the vine, ye are the branches: He that abideth in me, and I in him, the same bringeth forth much fruit: for without me ye can do nothing.")
                    )
                )
            )
        ),
        BibleBook(
            name = "Romans",
            description = "The gospel of righteousness by faith, hope, and victory.",
            category = "New Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 8,
                    verses = listOf(
                        BibleVerse(28, "And we know that all things work together for good to them that love God, to them who are the called according to his purpose."),
                        BibleVerse(31, "What shall we then say to these things? If God be for us, who can be against us?"),
                        BibleVerse(37, "Nay, in all these things we are more than conquerors through him that loved us."),
                        BibleVerse(38, "For I am persuaded, that neither death, nor life, nor angels, nor principalities, nor powers, nor things present, nor things to come,"),
                        BibleVerse(39, "Nor height, nor depth, nor any other creature, shall be able to separate us from the love of God, which is in Christ Jesus our Lord.")
                    )
                )
            )
        ),
        BibleBook(
            name = "Philippians",
            description = "A letter of radiant joy, ultimate peace, and gratitude.",
            category = "New Testament",
            chapters = listOf(
                BibleChapter(
                    chapterNumber = 4,
                    verses = listOf(
                        BibleVerse(4, "Rejoice in the Lord alway: and again I say, Rejoice."),
                        BibleVerse(6, "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God."),
                        BibleVerse(7, "And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus."),
                        BibleVerse(8, "Finally, brethren, whatsoever things are true, whatsoever things are honest, whatsoever things are just, whatsoever things are pure, whatsoever things are lovely, whatsoever things are of good report; if there be any virtue, and if there be any praise, think on these things."),
                        BibleVerse(13, "I can do all things through Christ which strengtheneth me.")
                    )
                )
            )
        )
    )
}
