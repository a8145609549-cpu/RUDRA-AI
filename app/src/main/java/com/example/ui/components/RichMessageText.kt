package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface TextBlock {
    data class Paragraph(val text: String) : TextBlock
    data class Heading(val text: String) : TextBlock
    data class BulletItem(val bullet: String, val text: String) : TextBlock
    data class CodeBlock(val code: String) : TextBlock
}

@Composable
fun RichMessageText(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val inlineCodeBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val codeBlockBg = MaterialTheme.colorScheme.surfaceContainer
    val codeTextColor = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.primary

    val blocks = remember(text) { parseBlocks(text) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is TextBlock.Heading -> {
                    Text(
                        text = parseInlineMarkdown(block.text, inlineCodeBg, codeTextColor),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = textColor,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                is TextBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, inlineCodeBg, codeTextColor),
                        style = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                    )
                }

                is TextBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = block.bullet,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, inlineCodeBg, codeTextColor),
                            style = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is TextBlock.CodeBlock -> {
                    Text(
                        text = block.code,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            color = codeTextColor,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(codeBlockBg, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

private fun parseBlocks(raw: String): List<TextBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<TextBlock>()
    val paragraphBuffer = mutableListOf<String>()
    val codeBuffer = mutableListOf<String>()
    var inCodeBlock = false

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(TextBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (inCodeBlock) {
                blocks.add(TextBlock.CodeBlock(codeBuffer.joinToString("\n")))
                codeBuffer.clear()
                inCodeBlock = false
            } else {
                flushParagraph()
                inCodeBlock = true
            }
            continue
        }

        if (inCodeBlock) {
            codeBuffer.add(line)
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
            continue
        }

        when {
            trimmed.startsWith("### ") -> {
                flushParagraph()
                blocks.add(TextBlock.Heading(trimmed.removePrefix("### ").trim()))
            }
            trimmed.startsWith("## ") -> {
                flushParagraph()
                blocks.add(TextBlock.Heading(trimmed.removePrefix("## ").trim()))
            }
            trimmed.startsWith("# ") -> {
                flushParagraph()
                blocks.add(TextBlock.Heading(trimmed.removePrefix("# ").trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                flushParagraph()
                blocks.add(TextBlock.BulletItem("•", trimmed.drop(2).trim()))
            }
            Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                flushParagraph()
                val dotIndex = trimmed.indexOf('.')
                val marker = trimmed.substring(0, dotIndex + 1)
                val body = trimmed.substring(dotIndex + 1).trim()
                blocks.add(TextBlock.BulletItem(marker, body))
            }
            else -> paragraphBuffer.add(trimmed)
        }
    }

    if (inCodeBlock && codeBuffer.isNotEmpty()) {
        blocks.add(TextBlock.CodeBlock(codeBuffer.joinToString("\n")))
    }
    flushParagraph()
    return blocks
}

private fun parseInlineMarkdown(
    input: String,
    inlineCodeBg: Color,
    codeTextColor: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = inlineCodeBg,
                            color = codeTextColor,
                            fontSize = 14.sp,
                        )
                    ) {
                        append(" ${input.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append('`')
                    i += 1
                }
            }
            input[i] == '*' && i + 1 < input.length && input[i + 1] != ' ' -> {
                val end = input.indexOf('*', i + 1)
                if (end != -1 && end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append('*')
                    i += 1
                }
            }
            else -> {
                append(input[i])
                i += 1
            }
        }
    }
}
