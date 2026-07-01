package com.example.moose.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LogLevel { INFO, WARN, ERROR }

@Entity(tableName = "log_entries")
data class LogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String
)
