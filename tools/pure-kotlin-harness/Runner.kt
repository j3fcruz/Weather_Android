import java.lang.reflect.InvocationTargetException
fun main(args: Array<String>) {
    var pass = 0; var failed = 0
    for (name in args) {
        val cls = Class.forName(name)
        for (m in cls.declaredMethods.filter { it.isAnnotationPresent(org.junit.Test::class.java) }.sortedBy { it.name }) {
            val inst = cls.getDeclaredConstructor().newInstance()
            try {
                cls.declaredMethods.filter { it.isAnnotationPresent(org.junit.Before::class.java) }.forEach { it.invoke(inst) }
                m.invoke(inst); pass++; println("PASS  ${cls.simpleName}.${m.name}")
            } catch (e: InvocationTargetException) { failed++; println("FAIL  ${cls.simpleName}.${m.name}: ${e.targetException}") }
            finally { cls.declaredMethods.filter { it.isAnnotationPresent(org.junit.After::class.java) }.forEach { it.invoke(inst) } }
        }
    }
    println("\n$pass passed, $failed failed")
    if (failed > 0) System.exit(1)
}
