package tn.esprit.pharmap.reservation.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.reservation.client.DrugCatalogClient;
import tn.esprit.pharmap.reservation.client.DrugResponse;
import tn.esprit.pharmap.reservation.client.PharmacyClient;
import tn.esprit.pharmap.reservation.client.PrescriptionClient;
import tn.esprit.pharmap.reservation.client.StockClient;
import tn.esprit.pharmap.reservation.domain.Reservation;
import tn.esprit.pharmap.reservation.domain.ReservationRepository;
import tn.esprit.pharmap.reservation.domain.ReservationStatus;
import tn.esprit.pharmap.reservation.domain.ReservationStatusHistory;
import tn.esprit.pharmap.reservation.domain.ReservationStatusHistoryRepository;
import tn.esprit.pharmap.reservation.domain.ReservationStockHold;
import tn.esprit.pharmap.reservation.domain.ReservationStockHoldRepository;
import tn.esprit.pharmap.reservation.exception.ApiException;
import tn.esprit.pharmap.reservation.messaging.ReservationEventPublisher;
import tn.esprit.pharmap.reservation.web.ReservationRequest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class ReservationService {
	private static final Duration HOLD_DURATION = Duration.ofHours(2);

	private final ReservationRepository repository;
	private final DrugCatalogClient drugCatalogClient;
	private final PharmacyClient pharmacyClient;
	private final PrescriptionClient prescriptionClient;
	private final StockClient stockClient;
	private final ReservationEventPublisher eventPublisher;
	private final ReservationStatusHistoryRepository statusHistoryRepository;
	private final ReservationStockHoldRepository stockHoldRepository;
	private final boolean integrationsEnabled;

	public ReservationService(ReservationRepository repository,
							 DrugCatalogClient drugCatalogClient,
							 PharmacyClient pharmacyClient,
							 PrescriptionClient prescriptionClient,
							 StockClient stockClient,
							 ReservationEventPublisher eventPublisher,
							 ReservationStatusHistoryRepository statusHistoryRepository,
							 ReservationStockHoldRepository stockHoldRepository,
							 @Value("${reservation.integrations.enabled:true}") boolean integrationsEnabled) {
		this.repository = repository;
		this.drugCatalogClient = drugCatalogClient;
		this.pharmacyClient = pharmacyClient;
		this.prescriptionClient = prescriptionClient;
		this.stockClient = stockClient;
		this.eventPublisher = eventPublisher;
		this.statusHistoryRepository = statusHistoryRepository;
		this.stockHoldRepository = stockHoldRepository;
		this.integrationsEnabled = integrationsEnabled;
	}

	@Transactional
	@CircuitBreaker(name = "pharmacy")
	public Reservation create(String patientKeycloakId, ReservationRequest request) {
		if (patientKeycloakId == null || patientKeycloakId.isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "patientKeycloakId est obligatoire");
		}

		if (integrationsEnabled) {
			verifyPharmacy(request.pharmacyId());
			DrugResponse drug = verifyDrug(request.drugId());
			if (Boolean.TRUE.equals(drug.requiresPrescription())) {
				verifyPrescription(request.prescriptionId(), request.drugId());
			}

		}

		Instant now = Instant.now();
		Reservation reservation = new Reservation(
			patientKeycloakId,
			request.pharmacyId(),
			request.drugId(),
			request.quantity(),
			request.prescriptionId(),
			now,
			now.plus(HOLD_DURATION)
		);

		// Enregistrée avant le blocage : stock-service exige son numéro. Un refus du stock annule la transaction.
		reservation = repository.saveAndFlush(reservation);
		if (integrationsEnabled) {
			try {
				stockClient.hold(new StockClient.HoldRequest(
					request.pharmacyId(), request.drugId(), request.quantity(), reservation.getId()));
			} catch (FeignException exception) {
				if (exception.status() == 409) {
					throw new ApiException(HttpStatus.CONFLICT, "Stock insuffisant pour cette réservation");
				}
				throw unavailable("stock-service");
			} catch (Exception exception) {
				throw unavailable("stock-service");
			}
		}
		statusHistoryRepository.save(
			new ReservationStatusHistory(reservation, null,
				ReservationStatus.PENDING, "SYSTEM"));
		stockHoldRepository.save(new ReservationStockHold(reservation));

		eventPublisher.publish("reservation.created", reservation);
		return reservation;
	}

	@Transactional(readOnly = true)
	public List<Reservation> findMine(String patientKeycloakId) {
		if (patientKeycloakId == null || patientKeycloakId.isBlank()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "patientKeycloakId est obligatoire");
		}
		return repository.findByPatientKeycloakIdOrderByCreatedAtDesc(patientKeycloakId);
	}

	@Transactional(readOnly = true)
	public List<Reservation> findByPharmacy(Long pharmacyId, ReservationStatus status) {
		if (status == null) {
			return repository.findByPharmacyIdOrderByCreatedAtDesc(pharmacyId);
		}
		return repository.findByPharmacyIdAndStatusOrderByCreatedAtDesc(pharmacyId, status);
	}

	@Transactional(readOnly = true)
	public Reservation findById(Long id) {
		return repository.findById(id)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
	}

	@Transactional
	public Reservation update(Long id, ReservationRequest request) {
		Reservation reservation = lock(id);
		requireStatus(reservation, ReservationStatus.PENDING);
		requireNotExpired(reservation);
		if (integrationsEnabled) {
			verifyPharmacy(request.pharmacyId());
			DrugResponse drug = verifyDrug(request.drugId());
			if (Boolean.TRUE.equals(drug.requiresPrescription())) {
				verifyPrescription(request.prescriptionId(), request.drugId());
			}
			release(new ReservationRequest(
				reservation.getPharmacyId(), reservation.getDrugId(),
				reservation.getQuantity(), reservation.getPrescriptionId()), reservation.getId());
			try {
				stockClient.hold(new StockClient.HoldRequest(
					request.pharmacyId(), request.drugId(), request.quantity(), reservation.getId()));
			} catch (Exception exception) {
				throw unavailable("stock-service");
			}
		}
		reservation.update(request.pharmacyId(), request.drugId(),
			request.quantity(), request.prescriptionId());
		reservation = repository.saveAndFlush(reservation);
		stockHoldRepository.findByReservationId(id).ifPresent(hold -> {
			hold.release();
			stockHoldRepository.save(hold);
		});
		return reservation;
	}

	@Transactional
	public void delete(Long id) {
		Reservation reservation = lock(id);
		if (reservation.getStatus() != ReservationStatus.CANCELLED) {
			throw new ApiException(HttpStatus.CONFLICT,
				"Seule une réservation annulée peut être supprimée");
		}
		statusHistoryRepository.deleteByReservationId(id);
		stockHoldRepository.deleteByReservationId(id);
		repository.delete(reservation);
	}

	@Transactional
	public Reservation accept(Long id) {
		Reservation reservation = lock(id);
		requireStatus(reservation, ReservationStatus.PENDING);
		requireNotExpired(reservation);
		ReservationStatus previousStatus = reservation.getStatus();
		reservation.setStatus(ReservationStatus.ACCEPTED);
		reservation = repository.saveAndFlush(reservation);
		recordTransition(reservation, previousStatus, "PHARMACIST");
		eventPublisher.publish("reservation.accepted", reservation);
		return reservation;
	}

	@Transactional
	public Reservation pickup(Long id) {
		Reservation reservation = lock(id);
		requireStatus(reservation, ReservationStatus.ACCEPTED);
		requireNotExpired(reservation);
		if (integrationsEnabled) {
			// Les boîtes sortent du stock : sans confirmation, elles y reviendraient à la fin du blocage
			try {
				stockClient.confirm(new StockClient.ConfirmRequest(id));
			} catch (Exception exception) {
				throw unavailable("stock-service");
			}
		}
		ReservationStatus previousStatus = reservation.getStatus();
		reservation.setStatus(ReservationStatus.PICKED_UP);
		reservation = repository.saveAndFlush(reservation);
		recordTransition(reservation, previousStatus, "PHARMACIST");
		return reservation;
	}

	@Transactional
	public Reservation cancel(Long id) {
		Reservation reservation = lock(id);
		if (reservation.getStatus() == ReservationStatus.PICKED_UP
			|| reservation.getStatus() == ReservationStatus.CANCELLED
			|| reservation.getStatus() == ReservationStatus.EXPIRED) {
			throw new ApiException(HttpStatus.CONFLICT, "Cette réservation ne peut plus être annulée");
		}
		ReservationStatus previousStatus = reservation.getStatus();
		reservation.setStatus(ReservationStatus.CANCELLED);
		reservation = repository.saveAndFlush(reservation);
		releaseReservation(reservation);
		recordTransition(reservation, previousStatus, "PATIENT_OR_PHARMACIST");
		eventPublisher.publish("reservation.cancelled", reservation);
		return reservation;
	}

	@Transactional
	public int expireOverdueReservations() {
		List<Reservation> overdue = repository.findByStatusInAndExpiresAtBefore(
			List.of(ReservationStatus.PENDING, ReservationStatus.ACCEPTED), Instant.now());
		for (Reservation reservation : overdue) {
			ReservationStatus previousStatus = reservation.getStatus();
			reservation.setStatus(ReservationStatus.EXPIRED);
			repository.save(reservation);
			releaseReservation(reservation);
			recordTransition(reservation, previousStatus, "SYSTEM");
			eventPublisher.publish("reservation.expired", reservation);
		}
		return overdue.size();
	}

	@CircuitBreaker(name = "drug-catalog")
	private DrugResponse verifyDrug(Long drugId) {
		try {
			DrugResponse drug = drugCatalogClient.getDrug(drugId);
			if (drug == null) {
				throw new ApiException(HttpStatus.NOT_FOUND, "Médicament introuvable");
			}
			return drug;
		} catch (FeignException.NotFound exception) {
			throw new ApiException(HttpStatus.NOT_FOUND, "Médicament introuvable");
		} catch (FeignException exception) {
			throw unavailable("drug-catalog-service");
		}
	}

	@CircuitBreaker(name = "pharmacy")
	private void verifyPharmacy(Long pharmacyId) {
		try {
			pharmacyClient.getPharmacy(pharmacyId);
		} catch (FeignException.NotFound exception) {
			throw new ApiException(HttpStatus.NOT_FOUND, "Pharmacie introuvable");
		} catch (FeignException exception) {
			throw unavailable("pharmacy-service");
		}
	}

	@CircuitBreaker(name = "prescription")
	private void verifyPrescription(Long prescriptionId, Long drugId) {
		if (prescriptionId == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST,
				"Une ordonnance valide est obligatoire pour ce médicament");
		}
		try {
			Boolean covers = prescriptionClient.covers(prescriptionId, drugId);
			if (!Boolean.TRUE.equals(covers)) {
				throw new ApiException(HttpStatus.FORBIDDEN,
					"L'ordonnance ne couvre pas ce médicament");
			}
		} catch (FeignException.NotFound exception) {
			throw new ApiException(HttpStatus.NOT_FOUND, "Ordonnance introuvable");
		} catch (FeignException exception) {
			throw unavailable("prescription-service");
		}
	}

	private Reservation lock(Long id) {
		return repository.findLockedById(id)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
	}

	private void requireStatus(Reservation reservation, ReservationStatus expected) {
		if (reservation.getStatus() != expected) {
			throw new ApiException(HttpStatus.CONFLICT,
				"Transition impossible depuis l'état " + reservation.getStatus());
		}
	}

	private void recordTransition(Reservation reservation,
								  ReservationStatus fromStatus,
								  String changedBy) {
		statusHistoryRepository.save(new ReservationStatusHistory(
			reservation, fromStatus, reservation.getStatus(), changedBy));
	}

	private void requireNotExpired(Reservation reservation) {
		if (reservation.getExpiresAt().isBefore(Instant.now())) {
			throw new ApiException(HttpStatus.CONFLICT, "La réservation a expiré");
		}
	}

	private void releaseReservation(Reservation reservation) {
		if (integrationsEnabled) {
			release(new ReservationRequest(
				reservation.getPharmacyId(),
				reservation.getDrugId(),
				reservation.getQuantity(),
				reservation.getPrescriptionId()), reservation.getId());
		}
		stockHoldRepository.findByReservationId(reservation.getId()).ifPresent(hold -> {
			hold.release();
			stockHoldRepository.save(hold);
		});
	}

	private void release(ReservationRequest request, Long reservationId) {
		try {
			stockClient.release(new StockClient.ReleaseRequest(
				request.pharmacyId(), request.drugId(), request.quantity(), reservationId));
		} catch (Exception exception) {
			throw unavailable("stock-service");
		}
	}

	private ApiException unavailable(String service) {
		return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
			"Service " + service + " indisponible, réessayez");
	}
}
