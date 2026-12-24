package com.zyrovent.glauncher.data

import java.text.Normalizer

/**
 * Primera barrera offline para el GChat de Android. Cubre insultos, odio,
 * contenido sexual y amenazas en español/inglés/portugués/francés/alemán/italiano.
 * La barrera definitiva debe vivir en el backend; esto evita lo evidente sin red.
 */
object Moderation {

    private val reglas = linkedMapOf(
        "insultos" to listOf(
            "pendejo", "pendeja", "cabron", "mierda", "joder", "puta", "puto",
            "hijo de puta", "gilipollas", "imbecil", "zorra", "perra", "culero",
            "verga", "estupido", "mamon", "pinche", "fuck", "shit", "bitch",
            "asshole", "bastard", "cunt", "dick", "motherfucker", "retard",
            "merde", "connard", "salope", "pute", "scheisse", "wichser",
            "arschloch", "cazzo", "stronzo", "puttana", "merda", "caralho"
        ),
        "odio o discriminación" to listOf(
            "maricon", "travelo", "negrata", "sudaca", "faggot", "fag",
            "nigger", "nigga", "chink", "spic", "kike", "subnormal"
        ),
        "contenido sexual" to listOf(
            "porno", "pornografia", "hentai", "nsfw", "masturbar", "mamada",
            "felacion", "orgia", "violacion", "onlyfans", "sexo explicito",
            "blowjob", "handjob", "cumshot", "dildo", "orgy", "rape"
        ),
        "amenazas" to listOf(
            "te voy a matar", "matate", "suicidate", "ojala te mueras",
            "te voy a violar", "kill yourself", "kys", "i will kill you",
            "go die", "hope you die"
        )
    )

    private val patrones: List<Pair<String, Regex>> = reglas.flatMap { (categoria, palabras) ->
        palabras.map { palabra -> categoria to construirPatron(palabra) }
    }

    private fun normalizar(texto: String): String {
        val sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return sinAcentos
            .replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
            .lowercase()
            .replace('0', 'o').replace('1', 'i').replace('3', 'e')
            .replace('4', 'a').replace('5', 's').replace('7', 't')
            .replace('@', 'a').replace('$', 's')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun construirPatron(palabra: String): Regex {
        val cuerpo = palabra.mapIndexed { indice, caracter ->
            when {
                caracter == ' ' -> "\\s+"
                indice == palabra.lastIndex -> Regex.escape(caracter.toString())
                else -> Regex.escape(caracter.toString()) + "[\\W_]*"
            }
        }.joinToString("")
        return Regex("\\b$cuerpo\\b", RegexOption.IGNORE_CASE)
    }

    /** Devuelve la categoría detectada o null si el texto está limpio. */
    fun motivo(texto: String): String? {
        val limpio = normalizar(texto)
        if (limpio.isEmpty()) return null
        for ((categoria, patron) in patrones) {
            if (patron.containsMatchIn(limpio)) return categoria
        }
        return null
    }
}
