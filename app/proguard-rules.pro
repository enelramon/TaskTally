# Reglas R8/ProGuard específicas de TaskTally.
# Retrofit 2.9+, OkHttp, Room, Hilt, Coroutines, Navigation 3 y kotlinx.serialization
# incluyen sus propias consumer keep rules, por lo que no se duplican aquí.

# Moshi con KotlinJsonAdapterFactory (reflexión) inspecciona campos y constructores de DTOs en runtime.
-keep,allowshrinking class edu.ucne.tasktally.data.remote.DTOs.** {
    <fields>;
    <init>(...);
}
