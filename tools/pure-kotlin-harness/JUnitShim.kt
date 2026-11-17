package org.junit
annotation class Test
annotation class Before
annotation class After
object Assert {
    private fun f(m: String): Nothing = throw AssertionError(m)
    @JvmStatic fun assertEquals(expected: Any?, actual: Any?) { if (expected != actual) f("expected <$expected> but was <$actual>") }
    @JvmStatic fun assertEquals(expected: Long, actual: Long) { if (expected != actual) f("expected <$expected> but was <$actual>") }
    @JvmStatic fun assertEquals(expected: Double, actual: Double, delta: Double) { if (Math.abs(expected - actual) > delta) f("expected <$expected> but was <$actual>") }
    @JvmStatic fun assertTrue(c: Boolean) { if (!c) f("expected true") }
    @JvmStatic fun assertTrue(msg: String, c: Boolean) { if (!c) f(msg) }
    @JvmStatic fun assertFalse(c: Boolean) { if (c) f("expected false") }
    @JvmStatic fun assertNull(o: Any?) { if (o != null) f("expected null but was <$o>") }
    @JvmStatic fun assertNotNull(o: Any?) { if (o == null) f("expected not null") }
    @JvmStatic fun fail(msg: String): Nothing = f(msg)
}
