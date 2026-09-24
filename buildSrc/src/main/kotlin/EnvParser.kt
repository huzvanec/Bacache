import org.gradle.api.tasks.JavaExec
import java.io.File

private val QUOTES = setOf('"', '\'')
private val COMMENT_DELIMITERS = setOf('#', ';')

class EnvParseException(message: String) : RuntimeException(message)

fun parseEnv(file: File): Map<String, String> {
    val varsToLoad = linkedMapOf<String, String>()

    file.readLines()
        .map { it.trim() }
        .forEachIndexed { i, line ->
            if (line.isEmpty() || line.first() in COMMENT_DELIMITERS) return@forEachIndexed
            val lineNumber = i + 1
            val splitIndex = line.indexOf('=')

            // Key
            if (splitIndex == -1) throw EnvParseException("Missing equals sign on line $lineNumber: $line")

            val key = line.substring(0, splitIndex).trim()
            if (key.isEmpty()) throw EnvParseException("Empty key on line $lineNumber: $line")

            // Value
            val rawValue = line.substring(splitIndex + 1).trim()

            // Safely handle empty values
            if (rawValue.isEmpty()) {
                varsToLoad[key] = ""
                return@forEachIndexed // Move to the next line
            }

            val valueChars = rawValue.toCharArray()
            val iter = valueChars.iterator()

            // Determine if the value is wrapped in quotes
            val firstChar = valueChars.first()
            val quote: Char? = if (firstChar in QUOTES) {
                iter.nextChar() // Consume the opening quote
                firstChar
            } else null

            val value = StringBuilder()
            var escaped = false

            // Iterate through the remaining characters
            while (iter.hasNext()) {
                val char = iter.nextChar()

                when (char) {
                    '\\' -> {
                        if (escaped) {
                            value.append(char)
                            escaped = false // Reset, escaped backslash
                        } else escaped = true // Flag the next character to be treated literally
                    }

                    quote -> {
                        if (escaped) {
                            value.append(char)
                            escaped = false
                        } else {
                            // End of the quoted string, ensure no trailing text follows it
                            while (iter.hasNext()) {
                                val trailingChar = iter.nextChar()
                                if (trailingChar.isWhitespace()) continue
                                if (trailingChar in COMMENT_DELIMITERS) break // Inline comment is allowed

                                throw EnvParseException("Trailing text after end quote on line $lineNumber: $line")
                            }
                            break // End of this line
                        }
                    }

                    in COMMENT_DELIMITERS -> {
                        if (escaped || quote != null) {
                            // Treat as a literal character if escaped or inside quoted value
                            value.append(char)
                            escaped = false
                        } else {
                            // Unescaped, unquoted comment delimiter means this is the end of line
                            break
                        }
                    }

                    else -> {
                        value.append(char)
                        escaped = false
                    }
                }
            }

            // Trim trailing spaces that might have preceded an inline comment
            varsToLoad[key] = if (quote == null) value.toString().trimEnd() else value.toString()
        }

    return varsToLoad
}

fun JavaExec.loadEnv(varsToLoad: Map<String, String>) {
    val loadedVars = linkedSetOf<String>()
    val skippedVars = linkedSetOf<String>()

    varsToLoad.forEach { (key, value) ->
        if (environment[key] == null) {
            environment(key, value)
            loadedVars += key
        } else {
            println("Skipping environment variable '$key': already set in environment")
            skippedVars += key
        }
    }

    if (loadedVars.isNotEmpty()) println(
        "Loaded ${loadedVars.size} environment variables: $loadedVars"
    )
    if (skippedVars.isNotEmpty()) println(
        "Skipped ${skippedVars.size} environment variables: $skippedVars"
    )
}