package com.example.wiztroller

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform