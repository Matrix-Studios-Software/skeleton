package ltd.matrixstudios.skeleton.hosting

import io.ktor.http.*

class HostingException(val status: HttpStatusCode, message: String) : RuntimeException(message)
