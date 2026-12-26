package ltd.matrixstudios.skeleton.auth

sealed interface Caller
{
    data object Admin : Caller

    data class User(val id: String) : Caller
}
