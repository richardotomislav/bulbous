package com.rtapps.bulbous.di

import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.schedule.ScheduleEngine
import com.rtapps.bulbous.util.AndroidBatteryExemption
import com.rtapps.bulbous.util.AndroidExactAlarm
import com.rtapps.bulbous.util.AndroidNotificationPermission
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Android platform module: [BulbStorage] backed by SharedPreferences, the notice permission and
 * the Schedule engine, all bound to the Application context supplied via `androidContext()` in
 * `startKoin`.
 */
val platformModule = module {
    single {
        BulbStorage().apply { setContext(androidContext()) }
    }
    single {
        AndroidNotificationPermission(androidContext())
    }
    single {
        AndroidBatteryExemption(androidContext())
    }
    single {
        AndroidExactAlarm(androidContext())
    }
    single {
        ScheduleEngine(androidContext(), get(), get())
    }
}
