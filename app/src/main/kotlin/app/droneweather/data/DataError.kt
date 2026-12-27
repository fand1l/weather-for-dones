package app.droneweather.data

sealed interface DataError {
    data object Network : DataError
    data class Server(val code: Int) : DataError
    data object Format : DataError
}
