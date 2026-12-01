package com.pokebase.api.common.config

// Docker Compose와 Spring은 .env의 따옴표·공백·이스케이프를 다르게 읽으므로, 똑같이 읽는 형식만 허용한다.
internal object LocalEnvFile {
    private val ENTRY = Regex("([A-Z][A-Z0-9_]*)=[A-Za-z0-9._-]+")

    // 값이 노출되지 않도록 줄 번호만 알린다.
    fun requireSupported(lines: List<String>) {
        val names = mutableSetOf<String>()
        lines.forEachIndexed { index, line ->
            if (line.isBlank() || line.startsWith("#")) return@forEachIndexed
            val entry = requireNotNull(ENTRY.matchEntire(line)) {
                ".env ${index + 1}번째 줄은 이름=값 형식이어야 하며, 값에는 영문·숫자와 . _ -만 사용할 수 있습니다."
            }
            require(names.add(entry.groupValues[1])) { ".env ${index + 1}번째 줄의 이름이 중복됩니다." }
        }
    }
}
