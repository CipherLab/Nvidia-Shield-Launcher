package dev.mat.shieldlauncher.plex

fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.getResource("/plex/$name")) { "missing fixture $name" }.readText()

const val BASE = "http://127.0.0.1:32400"
const val TOKEN = "tok123"
