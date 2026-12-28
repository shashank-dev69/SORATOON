package com.soratoon.app.data

import kotlinx.serialization.Serializable

@Serializable
data class RepoJson(
    val name: String = "Unnamed Repo",
    val description: String? = null,
    val manifestVersion: Int = 1,
    val pluginLists: List<String> = emptyList()
)

@Serializable
data class RemotePlugin(
    val internalName: String = "",
    val name: String = "",
    val description: String? = null,
    val url: String = "",
    val version: Int = 1,
    val apiVersion: Int = 1,
    val status: Int = 1,
    val language: String? = null,
    val authors: List<String> = emptyList(),
    val tvTypes: List<String> = emptyList(),
    val iconUrl: String? = null,
    val fileSize: Long? = null,
    val repositoryUrl: String? = null
)

@Serializable
data class SavedRepo(
    val url: String,
    val name: String,
    val description: String? = null,
    val pluginLists: List<String> = emptyList()
)

@Serializable
data class InstalledPlugin(
    val internalName: String,
    val name: String,
    val version: Int,
    val filePath: String,
    val sourceUrl: String? = null,
    val repoUrl: String? = null,
    val iconUrl: String? = null,
    val enabled: Boolean = true
)

@Serializable
data class PluginManifest(
    val name: String? = null,
    val pluginClassName: String? = null,
    val requiresResources: Boolean = false,
    val version: Int? = null
)
