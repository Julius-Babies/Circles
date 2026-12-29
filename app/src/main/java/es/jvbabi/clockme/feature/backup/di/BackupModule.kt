package es.jvbabi.clockme.feature.backup.di

import es.jvbabi.clockme.feature.backup.ui.BackupViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val backupModule = module {
    viewModelOf(::BackupViewModel)
}
