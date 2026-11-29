package com.github.jinahya.postgresql.demodb.data;

import jakarta.persistence.EntityManager;
import com.github.jinahya.postgresql.demodb.persistence.__Entity_TestUtils;
import com.github.jinahya.object.randomizer.ObjectRandomizerUtils;
import com.github.jinahya.persistence.test.util.EntityPersisterUtils;
import com.github.jinahya.postgresql.demodb.persistence.Airplane;
import com.github.jinahya.postgresql.demodb.persistence.AirplaneData;
import com.github.jinahya.postgresql.demodb.persistence.Airport;
import com.github.jinahya.postgresql.demodb.persistence.AirportData;
import com.github.jinahya.postgresql.demodb.persistence.BoardingPass;
import com.github.jinahya.postgresql.demodb.persistence.Booking;
import com.github.jinahya.postgresql.demodb.persistence.Flight;
import com.github.jinahya.postgresql.demodb.persistence.Route;
import com.github.jinahya.postgresql.demodb.persistence.Seat;
import com.github.jinahya.postgresql.demodb.persistence.Segment;
import com.github.jinahya.postgresql.demodb.persistence.Ticket;
import com.github.jinahya.postgresql.demodb.persistence.Timetable;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.boot.test.context.TestComponent;

/**
 * Persists the fixtures a {@code @DataJpaTest} needs, through the repositories, never through the
 * entity manager.
 * <p>
 * Each method randomizes an entity with the upstream randomizer, gives it whatever it refers to
 * (persisted the same way, or passed in), and saves it through that entity's repository. The
 * randomizers draw lower-case codes and validity periods in the 2030s, so a fixture never collides
 * with an installed row, should the H2 of a cached context hold any; the views of the database are
 * tables on the H2, so a row of {@code airplanes}, {@code airports} or {@code timetable} can be
 * saved as well.
 * <p>
 * {@link _Repository_DataJpaTest} imports it; a slice test reaches it as {@code fixtures()}.
 */
@TestComponent
class _Repository_DataJpaTest_Fixtures {

    /**
     * Returns a randomized instance of the specified class, through its upstream
     * {@code <Entity>_Randomizer}.
     *
     * @param clazz the class to randomize.
     * @param <T>   the type of the class.
     * @return a randomized instance.
     */
    static <T> T randomized(final Class<T> clazz) {
        return ObjectRandomizerUtils.newRandomizedInstanceOf(clazz).orElseThrow();
    }

    // -----------------------------------------------------------------------------------------------------------------

    /**
     * Inserts a row into the view's table, which H2 generates for the view, and returns it read
     * back; the row refers to its {@code airplanes_data} row, a foreign key on that table.
     *
     * @return the airplane read back.
     */
    Airplane airplane() {
        final var data = airplaneData();
        entityManager.flush();
        final var random = ThreadLocalRandom.current();
        entityManager.createNativeQuery("""
                        insert into airplanes (airplane_code, model, range, speed)
                        values (?1, ?2, ?3, ?4)""")
                .setParameter(1, data.getAirplaneCode())
                .setParameter(2, "Model " + data.getAirplaneCode())
                .setParameter(3, random.nextInt(1000, 20000))
                .setParameter(4, random.nextInt(500, 1000))
                .executeUpdate();
        return entityManager.find(Airplane.class, data.getAirplaneCode());
    }

    AirplaneData airplaneData() {
        return EntityPersisterUtils.newPersistedInstanceOf(entityManager, AirplaneData.class);
    }

    /**
     * Inserts a row into the view's table, which H2 generates for the view, and returns it read
     * back; the row refers to its {@code airports_data} row, a foreign key on that table.
     *
     * @return the airport read back.
     */
    Airport airport() {
        final var data = airportData();
        entityManager.flush();
        entityManager.createNativeQuery("""
                        insert into airports (airport_code, airport_name, city, country, coordinates,
                                              timezone)
                        values (?1, ?2, ?3, ?4, ?5, ?6)""")
                .setParameter(1, data.getAirportCode())
                .setParameter(2, "Airport " + data.getAirportCode())
                .setParameter(3, "City " + data.getAirportCode())
                .setParameter(4, "Country " + data.getAirportCode())
                .setParameter(5, "(0,0)")
                .setParameter(6, data.getTimezone().getId())
                .executeUpdate();
        return entityManager.find(Airport.class, data.getAirportCode());
    }

    AirportData airportData() {
        return EntityPersisterUtils.newPersistedInstanceOf(entityManager, AirportData.class);
    }

    Booking booking() {
        return bookingRepository.save(randomized(Booking.class));
    }

    Flight flight() {
        return flightRepository.save(randomized(Flight.class));
    }

    /**
     * Saves a randomized route between the specified airports, flown by the specified airplane.
     *
     * @param departure the airport of departure.
     * @param arrival   the airport of arrival.
     * @param airplane  the airplane.
     * @return the saved route.
     */
    Route route(final AirportData departure, final AirportData arrival,
                final AirplaneData airplane) {
        final var route = randomized(Route.class);
        __Entity_TestUtils.setAssociations(route, departure, arrival, airplane);
        return routeRepository.save(route);
    }

    Route route() {
        return route(airportData(), airportData(), airplaneData());
    }

    /**
     * Saves a randomized seat of the specified airplane.
     *
     * @param airplane the airplane.
     * @return the saved seat; the id is derived from the airplane and the seat number, so what
     *         comes back may be a merged copy.
     */
    Seat seat(final AirplaneData airplane) {
        final var randomized = randomized(Seat.class);
        final var seat = Seat.of(airplane, randomized.getSeatNo());
        seat.setFareConditions(randomized.getFareConditions());
        return seatRepository.save(seat);
    }

    Seat seat() {
        return seat(airplaneData());
    }

    /**
     * Saves a randomized ticket of the specified booking.
     *
     * @param booking the booking.
     * @return the saved ticket.
     */
    Ticket ticket(final Booking booking) {
        final var ticket = randomized(Ticket.class);
        __Entity_TestUtils.setBooking(ticket, booking);
        return ticketRepository.save(ticket);
    }

    Ticket ticket() {
        return ticket(booking());
    }

    /**
     * Saves a randomized segment of the specified ticket on the specified flight.
     *
     * @param ticket the ticket.
     * @param flight the flight.
     * @return the saved segment; the id is derived from the two, so what comes back may be a merged
     *         copy.
     */
    Segment segment(final Ticket ticket, final Flight flight) {
        final var randomized = randomized(Segment.class);
        final var segment = Segment.of(ticket, flight);
        segment.setFareConditions(randomized.getFareConditions());
        segment.setPrice(randomized.getPrice());
        return segmentRepository.save(segment);
    }

    Segment segment() {
        return segment(ticket(), flight());
    }

    /**
     * Saves a randomized boarding pass of the specified segment.
     *
     * @param segment the segment.
     * @return the saved boarding pass; the id is the segment's, so what comes back may be a merged
     *         copy.
     */
    BoardingPass boardingPass(final Segment segment) {
        final var randomized = randomized(BoardingPass.class);
        final var boardingPass = BoardingPass.of(segment);
        boardingPass.setSeatNo(randomized.getSeatNo());
        boardingPass.setBoardingNo(randomized.getBoardingNo());
        boardingPass.setBoardingTime(randomized.getBoardingTime());
        return boardingPassRepository.save(boardingPass);
    }

    BoardingPass boardingPass() {
        return boardingPass(segment());
    }

    /**
     * Inserts a row into the view's table, which H2 generates for the view, and returns it read
     * back; the row refers to its flight, its airports and its airplane, foreign keys on that
     * table. It departs at 10:00 UTC, 13:00 local, on the same day.
     *
     * @return the row read back.
     */
    Timetable timetable() {
        final var flightId =
                EntityPersisterUtils.newPersistedInstanceOf(entityManager, Flight.class)
                        .getFlightId();
        final var departure = airportData();
        final var arrival = airportData();
        final var airplane = airplaneData();
        entityManager.flush();
        final var scheduledDeparture = OffsetDateTime.of(2031, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC);
        entityManager.createNativeQuery("""
                        insert into timetable (flight_id, route_no, departure_airport,
                                               arrival_airport, status, airplane_code,
                                               scheduled_departure, scheduled_departure_local,
                                               scheduled_arrival, scheduled_arrival_local)
                        values (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10)""")
                .setParameter(1, flightId)
                .setParameter(2, "PG0001")
                .setParameter(3, departure.getAirportCode())
                .setParameter(4, arrival.getAirportCode())
                .setParameter(5, "Scheduled")
                .setParameter(6, airplane.getAirplaneCode())
                .setParameter(7, scheduledDeparture)
                .setParameter(8, scheduledDeparture.plusHours(3L).toLocalDateTime())
                .setParameter(9, scheduledDeparture.plusHours(2L))
                .setParameter(10, scheduledDeparture.plusHours(5L).toLocalDateTime())
                .executeUpdate();
        return entityManager.find(Timetable.class, flightId);
    }

    // -----------------------------------------------------------------------------------------------------------------
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AirplaneDataRepository airplaneDataRepository;

    @Autowired
    private AirportDataRepository airportDataRepository;

    @Autowired
    private BoardingPassRepository boardingPassRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private FlightRepository flightRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private SeatRepository seatRepository;

    @Autowired
    private SegmentRepository segmentRepository;

    @Autowired
    private TicketRepository ticketRepository;

}
