package com.sunshine.freeform.room

import androidx.room.Entity
import androidx.room.PrimaryKey


/**
 * @author sunshine
 * @date 2021/1/31
 */
@Entity
class NotificationAppsEntity(
//    @PrimaryKey(autoGenerate = true)
//    val id: Int,
    @PrimaryKey
    val packageName: String,

    val userId: Int = 0
)

