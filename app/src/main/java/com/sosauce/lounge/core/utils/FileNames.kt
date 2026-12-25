package com.sosauce.lounge.core.utils

fun numberedNames(name: String): Sequence<String> {
    val stem = name.substringBeforeLast('.')
    val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    return sequenceOf(name) + generateSequence(1) { it + 1 }.map { "$stem ($it)$extension" }
}
