package com.example.proyectobelmonte1.data.remote.dto

import com.google.gson.annotations.SerializedName

data class RegistrarDispositivoRequest(
    @SerializedName("token") val token: String,
    @SerializedName("plataforma") val plataforma: String = "ANDROID"
)
