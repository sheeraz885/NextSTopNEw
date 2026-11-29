package com.yourteam.nextstop.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NextStopDao {
    // ─── Buses ────────────────────────────────────────────────────────
    @Query("SELECT * FROM buses ORDER BY busNumber ASC")
    fun observeBuses(): Flow<List<BusEntity>>

    @Query("SELECT * FROM buses WHERE busId = :busId LIMIT 1")
    suspend fun getBus(busId: String): BusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBus(bus: BusEntity)

    @Query("UPDATE buses SET busNumber = :busNumber, busName = :busName, status = :status WHERE busId = :busId")
    suspend fun updateBus(busId: String, busNumber: String, busName: String, status: String)

    @Query("UPDATE buses SET status = :status WHERE busId = :busId")
    suspend fun updateBusStatus(busId: String, status: String)

    @Query("DELETE FROM buses WHERE busId = :busId")
    suspend fun deleteBus(busId: String)

    // ─── Routes ───────────────────────────────────────────────────────
    @Query("SELECT * FROM routes")
    fun observeRoutes(): Flow<List<RouteEntity>>

    @Query("SELECT * FROM routes")
    suspend fun getAllRoutes(): List<RouteEntity>

    @Query("SELECT * FROM routes WHERE routeId = :routeId LIMIT 1")
    suspend fun getRoute(routeId: String): RouteEntity?

    @Query("SELECT * FROM routes WHERE assignedDriverId = :driverId")
    fun observeAssignedRoutes(driverId: String): Flow<List<RouteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoute(route: RouteEntity)

    @Query("UPDATE routes SET assignedDriverId = :driverId WHERE routeId = :routeId")
    suspend fun updateRouteDriver(routeId: String, driverId: String?)

    @Query("DELETE FROM routes WHERE routeId = :routeId")
    suspend fun deleteRoute(routeId: String)

    // ─── Users & Drivers ──────────────────────────────────────────────
    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    suspend fun getUser(uid: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE role = 'driver'")
    fun observeDrivers(): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE users SET homeStopId = :homeStopId WHERE uid = :uid")
    suspend fun updateHomeStopId(uid: String, homeStopId: String)

    @Query("UPDATE users SET assignedStopId = :assignedStopId WHERE uid = :uid")
    suspend fun updateAssignedStopId(uid: String, assignedStopId: String)

    @Query("UPDATE users SET alertEnabled = :enabled WHERE uid = :uid")
    suspend fun updateAlertEnabled(uid: String, enabled: Boolean)

    @Query("UPDATE users SET name = :newName WHERE uid = :uid")
    suspend fun updateUserName(uid: String, newName: String)

    @Query("UPDATE users SET isAuthorized = :authorized, isActive = :active WHERE uid = :uid")
    suspend fun updateDriverStatus(uid: String, authorized: Boolean, active: Boolean)

    @Query("DELETE FROM users WHERE uid = :uid")
    suspend fun deleteUser(uid: String)

    // ─── Invited Drivers ──────────────────────────────────────────────
    @Query("SELECT * FROM invited_drivers WHERE email = :email LIMIT 1")
    suspend fun getInvitedDriver(email: String): InvitedDriverEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvitedDriver(invite: InvitedDriverEntity)

    @Query("DELETE FROM invited_drivers WHERE email = :email")
    suspend fun deleteInvitedDriver(email: String)

    // ─── College / City Hub Location ──────────────────────────────────
    @Query("SELECT * FROM college_config WHERE id = 'college' LIMIT 1")
    fun observeCollegeLocation(): Flow<CollegeConfigEntity?>

    @Query("SELECT * FROM college_config WHERE id = 'college' LIMIT 1")
    suspend fun getCollegeLocation(): CollegeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollegeLocation(config: CollegeConfigEntity)
}
