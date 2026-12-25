package com.fabio.cashcontrol.data

import com.fabio.cashcontrol.domain.CategorySplit
import com.fabio.cashcontrol.domain.Ignore
import com.fabio.cashcontrol.domain.Share

/* Listas curtas gravadas como texto, usadas pelo banco e pelo backup. */

fun encodeShares(shares: List<Share>): String = shares.joinToString(";") { "${it.personId}=${it.cents}" }

fun decodeShares(text: String): List<Share> = text.split(';').filter { it.isNotEmpty() }
    .map { Share(it.substringBeforeLast('='), it.substringAfterLast('=').toLong()) }

fun encodeSplits(splits: List<CategorySplit>): String = splits.joinToString(";") { "${it.categoryId}=${it.cents}" }

fun decodeSplits(text: String): List<CategorySplit> = text.split(';').filter { it.isNotEmpty() }
    .map { CategorySplit(it.substringBeforeLast('='), it.substringAfterLast('=').toLong()) }

fun encodeIgnore(ignore: Set<Ignore>): String = ignore.joinToString(",") { it.name }

fun decodeIgnore(text: String): Set<Ignore> =
    text.split(',').filter { it.isNotEmpty() }.map { Ignore.valueOf(it) }.toSet()
