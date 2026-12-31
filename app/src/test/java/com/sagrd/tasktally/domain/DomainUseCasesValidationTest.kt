package com.sagrd.tasktally.domain

import com.sagrd.tasktally.domain.common.Resource
import com.sagrd.tasktally.domain.models.LoginResult
import com.sagrd.tasktally.domain.models.RecompensaMentor
import com.sagrd.tasktally.domain.models.TareaMentor
import com.sagrd.tasktally.domain.repository.AuthRepository
import com.sagrd.tasktally.domain.repository.GemaRepository
import com.sagrd.tasktally.domain.repository.MentorRepository
import com.sagrd.tasktally.domain.sync.SyncScheduler
import com.sagrd.tasktally.domain.usecases.auth.SignInWithGoogleUseCase
import com.sagrd.tasktally.domain.usecases.gema.tienda.CanjearRecompensaUseCase
import com.sagrd.tasktally.domain.usecases.mentor.recompensa.CreateRecompensaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.mentor.tarea.CreateTareaMentorLocalUseCase
import com.sagrd.tasktally.domain.usecases.sync.TriggerSyncUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainUseCasesValidationTest {

    @Test
    fun `canjearRecompensaUseCase rechaza id vacio o gemaId invalido`() = runTest {
        val repo = mockk<GemaRepository>(relaxed = true)
        val useCase = CanjearRecompensaUseCase(repo)

        assertTrue(useCase("", 1) is Resource.Error)
        assertTrue(useCase("rec-1", 0) is Resource.Error)
        coVerify(exactly = 0) { repo.canjearRecompensa(any(), any()) }
    }

    @Test
    fun `signInWithGoogleUseCase rechaza token vacio y delega token valido`() = runTest {
        val repo = mockk<AuthRepository>()
        coEvery { repo.signInWithGoogle("id-token-123") } returns Resource.Success(
            LoginResult(userId = "uid-1", username = "Tutor", role = "mentor")
        )
        val useCase = SignInWithGoogleUseCase(repo)

        val invalid = useCase("   ")
        assertTrue(invalid is Resource.Error)
        coVerify(exactly = 0) { repo.signInWithGoogle(any()) }

        val valid = useCase("  id-token-123  ")
        assertTrue(valid is Resource.Success)
        coVerify(exactly = 1) { repo.signInWithGoogle("id-token-123") }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createTareaMentorLocalUseCase rechaza puntos menores o iguales a cero`() = runTest {
        val repo = mockk<MentorRepository>(relaxed = true)
        val useCase = CreateTareaMentorLocalUseCase(repo)

        useCase(
            TareaMentor(
                titulo = "Ordenar cuarto",
                descripcion = "Desc",
                puntos = 0,
                dias = "Lun",
                repetir = 1,
                nombreImgVector = "img0"
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createRecompensaMentorLocalUseCase rechaza precio menor o igual a cero`() = runTest {
        val repo = mockk<MentorRepository>(relaxed = true)
        val useCase = CreateRecompensaMentorLocalUseCase(repo)

        useCase(
            RecompensaMentor(
                titulo = "Helado",
                descripcion = "Desc",
                precio = -10,
                nombreImgVector = "img0"
            )
        )
    }

    @Test
    fun `triggerSyncUseCase delega en SyncScheduler sin WorkManager`() {
        val scheduler = mockk<SyncScheduler>(relaxed = true)
        val useCase = TriggerSyncUseCase(scheduler)

        useCase()

        verify(exactly = 1) { scheduler.enqueueSync() }
    }
}
