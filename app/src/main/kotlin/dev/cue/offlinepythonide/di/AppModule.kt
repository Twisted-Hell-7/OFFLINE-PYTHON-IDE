package dev.cue.offlinepythonide.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.cue.offlinepythonide.data.ChaquopyPythonRuntime
import dev.cue.offlinepythonide.data.FileProjectRepository
import dev.cue.offlinepythonide.data.OfflinePackageRepository
import dev.cue.offlinepythonide.domain.PackageRepository
import dev.cue.offlinepythonide.domain.ProjectRepository
import dev.cue.offlinepythonide.domain.PythonRuntime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds @Singleton abstract fun bindProjectRepository(implementation: FileProjectRepository): ProjectRepository
    @Binds @Singleton abstract fun bindPythonRuntime(implementation: ChaquopyPythonRuntime): PythonRuntime
    @Binds @Singleton abstract fun bindPackageRepository(implementation: OfflinePackageRepository): PackageRepository
}
