package com.harsh.workout

import android.app.Application
import android.content.Context
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import com.harsh.workout.cloud.AccountState
import com.harsh.workout.core.AppData
import com.harsh.workout.core.deleteWorkout
import com.harsh.workout.core.emptyPhone
import com.harsh.workout.core.logWeight
import com.harsh.workout.core.setWorkoutNote
import com.harsh.workout.core.startWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Two phones and a pretend cloud. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AccountTest {
    private val screen = ApplicationProvider.getApplicationContext<Context>()
    private val server = FakeServer()
    private val today = LocalDate.of(2026, 12, 8)

    private inner class Phone(data: AppData = emptyPhone(), email: String = "sam@example.com") {
        val store = Demo.store(data)
        val signIn = FakeSignIn(email)
        val cloud = FakeCloud(server)
        val memory = FakeMemory()
        val account = account(store, signIn, cloud, memory)

        val data get() = store.data
        val state get() = account.state

        fun signIn() {
            account.signIn(screen)
            settle()
        }

        fun change(edit: (AppData) -> AppData) {
            store.update(edit)
            settle()
        }
    }

    /** Without a screen, nothing else tells Compose that state has changed. */
    private fun settle() = Snapshot.sendApplyNotifications()

    private fun signedIn(phone: Phone) = phone.state as AccountState.SignedIn

    @Test fun whatIsOnThePhoneGoesToTheAccountAndOnToASecondPhone() {
        val first = Phone(Demo.data())
        first.signIn()
        assertEquals("sam@example.com", signedIn(first).email)
        assertTrue(!signedIn(first).waiting)

        val second = Phone()
        second.signIn()
        assertEquals(first.data.finished, second.data.finished)
        assertEquals(first.data.routines, second.data.routines)
        assertEquals(first.data.bodyWeights, second.data.bodyWeights)
        assertEquals(first.data.settings, second.data.settings)
    }

    @Test fun changesTravelBothWays() {
        val first = Phone(Demo.data())
        first.signIn()
        val second = Phone()
        second.signIn()

        second.change { it.logWeight(today, 77.7) }
        assertEquals(77.7, first.data.bodyWeights.last().kg, 0.0)

        val id = first.data.finished.last().id
        first.change { it.setWorkoutNote(id, "Strong day") }
        assertEquals("Strong day", second.data.workout(id)!!.note)

        second.change { it.deleteWorkout(id) }
        assertNull(first.data.workout(id))
    }

    @Test fun aWorkoutInProgressStaysOnItsPhone() {
        val first = Phone(Demo.data())
        first.signIn()
        val second = Phone()
        second.signIn()
        first.change { it.startWorkout(null, Demo.at(12, 8, 18, 0)).first }
        assertNull(second.data.active)
        // And news from elsewhere doesn't disturb it.
        second.change { it.logWeight(today, 77.0) }
        assertTrue(first.data.active != null)
    }

    @Test fun changesMadeOfflineAreSentLater() {
        val first = Phone(Demo.data())
        first.signIn()
        val second = Phone()
        second.signIn()

        first.cloud.online = false
        first.change { it.logWeight(today, 76.0) }
        assertTrue(signedIn(first).waiting)
        assertEquals(78.4, second.data.bodyWeights.last().kg, 0.0)

        first.cloud.online = true
        settle()
        assertTrue(!signedIn(first).waiting)
        assertEquals(76.0, second.data.bodyWeights.last().kg, 0.0)
    }

    @Test fun signingOutEmptiesThePhoneButNotTheCloud() {
        val first = Phone(Demo.data())
        first.signIn()
        val stored = server.documents("sam").size

        first.account.signOut()
        settle()
        assertEquals(AccountState.SignedOut(), first.state)
        assertEquals(emptyPhone(), first.data)
        assertNull(first.memory.linkedUid)
        assertEquals(stored, server.documents("sam").size)

        val finished = Demo.data().finished.size
        first.signIn()
        assertEquals(finished, first.data.finished.size)
    }

    @Test fun signingOutWithUnsentChangesAsksFirst() {
        val phone = Phone(Demo.data())
        phone.signIn()
        phone.cloud.online = false
        phone.change { it.logWeight(today, 76.0) }

        phone.account.signOut()
        assertTrue(signedIn(phone).confirmSignOut)
        assertEquals(76.0, phone.data.bodyWeights.last().kg, 0.0)

        phone.account.signOut(evenIfUnsent = true)
        settle()
        assertEquals(emptyPhone(), phone.data)
    }

    @Test fun someoneNotInvitedGetsNowhereAndLosesNothing() {
        val data = Demo.data()
        val phone = Phone(data, email = "stranger@example.com")
        phone.signIn()
        assertTrue((phone.state as AccountState.SignedOut).message!!.contains("invite list"))
        assertEquals(data, phone.data)
        assertTrue(server.documents("stranger").isEmpty())
    }

    @Test fun onePersonsDataNeverMovesIntoAnothersAccount() {
        val phone = Phone(Demo.data())
        phone.signIn()
        // The app restarts having lost the sign-in, and someone else signs in on this phone.
        val restarted = Demo.store(phone.data)
        val reopened = account(restarted, FakeSignIn("alex@example.com"), FakeCloud(server), phone.memory)
        reopened.start()
        reopened.signIn(screen)
        settle()
        assertTrue(restarted.data.finished.isEmpty())
        assertTrue(server.documents("alex").keys.none { it.kind.collection == "workouts" })
        assertTrue(server.documents("sam").keys.any { it.kind.collection == "workouts" })
    }

    @Test fun reopeningTheAppCarriesOnSyncing() {
        val first = Phone(Demo.data())
        first.signIn()
        val second = Phone()
        second.signIn()
        // The app restarts with what it had saved.
        val restarted = Demo.store(first.data)
        val reopened = account(restarted, first.signIn, FakeCloud(server), first.memory)
        reopened.start()
        assertTrue(reopened.state is AccountState.SignedIn)
        second.change { it.logWeight(today, 75.0) }
        assertEquals(75.0, restarted.data.bodyWeights.last().kg, 0.0)
    }

    @Test fun losingAccessKeepsTheDataOnThePhone() {
        val phone = Phone(Demo.data())
        phone.signIn()
        server.revoked += "sam"
        phone.change { it.logWeight(today.plusDays(1), 74.0) }
        assertTrue(signedIn(phone).problem != null)
        assertEquals(74.0, phone.data.bodyWeights.last().kg, 0.0)
        // Signing out would lose it, so that asks first.
        phone.account.signOut()
        assertTrue(signedIn(phone).confirmSignOut)
    }

    @Test fun deletingTheAccountRemovesEverything() {
        val phone = Phone(Demo.data())
        phone.signIn()
        phone.account.delete(screen)
        settle()
        assertTrue(server.documents("sam").isEmpty())
        assertTrue(phone.signIn.deleted)
        assertEquals(emptyPhone(), phone.data)
    }
}
