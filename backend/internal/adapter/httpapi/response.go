package httpapi

import (
	"errors"
	"log"
	"strconv"
	"time"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

type errorDetail struct {
	Code    string            `json:"code"`
	Message string            `json:"message"`
	Fields  map[string]string `json:"fields,omitempty"`
}

type errorBody struct {
	Error errorDetail `json:"error"`
}

// statusByCode memetakan kode error domain ke status HTTP (docs/api-contract.md §2.4).
var statusByCode = map[domain.Code]int{
	domain.CodeValidation:         fiber.StatusBadRequest,
	domain.CodeUnauthenticated:    fiber.StatusUnauthorized,
	domain.CodeInvalidCredentials: fiber.StatusUnauthorized,
	domain.CodeAccountInactive:    fiber.StatusForbidden,
	domain.CodeForbidden:          fiber.StatusForbidden,
	domain.CodeNotFound:           fiber.StatusNotFound,
	domain.CodeDuplicate:          fiber.StatusConflict,
	domain.CodeInUse:              fiber.StatusConflict,
	domain.CodeGridConflict:       fiber.StatusConflict,
	domain.CodeLastAdmin:          fiber.StatusConflict,
	domain.CodeSelfChange:         fiber.StatusConflict,
}

// ErrorHandler dipasang di fiber.Config. Semua error keluar dalam format {"error": {...}}.
func ErrorHandler(c *fiber.Ctx, err error) error {
	var de *domain.Error
	if errors.As(err, &de) {
		status, ok := statusByCode[de.Code]
		if !ok {
			status = fiber.StatusInternalServerError
		}
		return writeError(c, status, string(de.Code), de.Message, de.Fields)
	}

	var fe *fiber.Error
	if errors.As(err, &fe) {
		switch fe.Code {
		case fiber.StatusNotFound, fiber.StatusMethodNotAllowed:
			return writeError(c, fe.Code, string(domain.CodeNotFound), "Endpoint tidak ditemukan", nil)
		case fiber.StatusTooManyRequests:
			return writeError(c, fe.Code, "RATE_LIMITED", "Terlalu banyak percobaan. Coba lagi sebentar lagi.", nil)
		case fiber.StatusBadRequest, fiber.StatusUnprocessableEntity, fiber.StatusRequestEntityTooLarge:
			return writeError(c, fiber.StatusBadRequest, string(domain.CodeValidation), "Format data tidak valid", nil)
		}
	}

	log.Printf("ERROR %s %s: %v", c.Method(), c.Path(), err)
	return writeError(c, fiber.StatusInternalServerError, "INTERNAL_ERROR", "Terjadi kesalahan pada server", nil)
}

func writeError(c *fiber.Ctx, status int, code, message string, fields map[string]string) error {
	return c.Status(status).JSON(errorBody{Error: errorDetail{Code: code, Message: message, Fields: fields}})
}

// sendData menulis respons sukses {"data": v}.
func sendData(c *fiber.Ctx, status int, v any) error {
	return c.Status(status).JSON(fiber.Map{"data": v})
}

// paramID membaca :id; nilai tidak valid diperlakukan sebagai data tidak ditemukan.
func paramID(c *fiber.Ctx, notFoundMsg string) (int64, error) {
	id, err := strconv.ParseInt(c.Params("id"), 10, 64)
	if err != nil || id < 1 {
		return 0, domain.NotFound(notFoundMsg)
	}
	return id, nil
}

// parseBody membaca body JSON ke dst; body rusak menjadi VALIDATION_ERROR.
func parseBody(c *fiber.Ctx, dst any) error {
	if err := c.BodyParser(dst); err != nil {
		return domain.NewError(domain.CodeValidation, "Format data tidak valid")
	}
	return nil
}

// formatTime memformat waktu sebagai ISO 8601 UTC, mis. 2026-12-16T08:30:00Z.
func formatTime(t time.Time) string { return t.UTC().Format(time.RFC3339) }

// Health menangani GET /health.
func Health(c *fiber.Ctx) error {
	return sendData(c, fiber.StatusOK, fiber.Map{"status": "ok"})
}
