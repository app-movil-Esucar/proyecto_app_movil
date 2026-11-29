package com.example.esucar.network

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    // Token del usuario que inició sesión
    var tokenSesion: String? = null

    // Dirección de nuestro proyecto Supabase
    const val BASE_URL =
        "https://byzorlnghzbujhtkdadk.supabase.co/"

    // Clave pública de Supabase
    const val API_KEY =
        "sb_publishable_VcMrcUao5km6vmi-k5U0ig_TG1Malys"

    // Bucket público de Supabase Storage donde se publican los materiales de estudio
    const val BUCKET_MATERIALES = "materiales_estudio"

    // Agregar la clave pública a cada solicitud
    private val cliente = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val solicitud = chain.request()
                .newBuilder()
                .addHeader("apikey", API_KEY)
                .build()

            chain.proceed(solicitud)
        }
        .build()

    // Configurar Retrofit
    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val apiService: ApiService = retrofit.create(ApiService::class.java)
}
