package es.jvbabi.clockme.domain.di

import es.jvbabi.clockme.domain.backup.RestoreBackupUseCase
import es.jvbabi.clockme.domain.calendar.SyncCalendarEventsUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val domainModule = module {
    // Single instance, so concurrent syncs (app and background) are serialized by its mutex
    single { SyncCalendarEventsUseCase(get(), get()) }
    factoryOf(::RestoreBackupUseCase)
}
