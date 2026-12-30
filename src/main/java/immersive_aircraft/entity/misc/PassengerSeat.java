package immersive_aircraft.entity.misc;

/**
 * Seating math shared by VehicleEntity.updatePassenger and unit tests.
 *
 * <p>Upstream 1.21.1 positions riders with
 * {@code passenger.getVehicleAttachmentPoint(this)}, which is (0, 0.6, 0) for
 * players and (0, 0, 0) for other entities. 1.12.2 has no attachment-point API,
 * so the player offset is subtracted here: a biplane seat at local
 * {@code y = 0.375} places the player's feet at {@code 0.375 - 0.6 = -0.225}.</p>
 */
public final class PassengerSeat {
    public static final float PLAYER_VEHICLE_ATTACHMENT_Y = 0.6f;

    private PassengerSeat() {
    }

    public static float attachmentY(boolean isPlayer) {
        return isPlayer ? PLAYER_VEHICLE_ATTACHMENT_Y : 0.0f;
    }

    /** Local Y of the passenger origin (feet) for a seat anchor at {@code seatY}. */
    public static float localY(float seatY, boolean isPlayer) {
        return seatY - attachmentY(isPlayer);
    }
}
