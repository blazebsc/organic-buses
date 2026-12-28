package eu.org.blake7.organicbuses

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform