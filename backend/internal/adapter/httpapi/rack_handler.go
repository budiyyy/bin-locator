package httpapi

import (
	"context"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// RackUseCase adalah kebutuhan handler rak; dipenuhi *usecase.RackService.
type RackUseCase interface {
	List(ctx context.Context, zoneID int64) ([]domain.Rack, error)
	Create(ctx context.Context, in domain.RackInput) (domain.Rack, error)
	Update(ctx context.Context, id int64, in domain.RackInput) (domain.Rack, error)
	Delete(ctx context.Context, id int64) error
}

// rackRequest adalah body POST/PUT /racks.
type rackRequest struct {
	ZoneID int64  `json:"zone_id"`
	Code   string `json:"code"`
	GridX  int    `json:"grid_x"`
	GridY  int    `json:"grid_y"`
}

func (r rackRequest) toInput() domain.RackInput {
	return domain.RackInput{ZoneID: r.ZoneID, Code: r.Code, X: r.GridX, Y: r.GridY}
}

// rackResponse adalah objek Rack admin (api-contract.md §8).
type rackResponse struct {
	ID        int64           `json:"id"`
	Zone      zoneRefResponse `json:"zone"`
	Code      string          `json:"code"`
	GridX     int             `json:"grid_x"`
	GridY     int             `json:"grid_y"`
	ItemCount int             `json:"item_count"`
	CreatedAt string          `json:"created_at"`
	UpdatedAt string          `json:"updated_at"`
}

func toRackResponse(r domain.Rack) rackResponse {
	return rackResponse{
		ID: r.ID, Zone: toZoneRefResponse(r.Zone), Code: r.Code, GridX: r.X, GridY: r.Y,
		ItemCount: r.ItemCount, CreatedAt: formatTime(r.CreatedAt), UpdatedAt: formatTime(r.UpdatedAt),
	}
}

const rackNotFoundMsg = "Rak tidak ditemukan"

// RackHandler menangani /racks (F7, admin).
type RackHandler struct {
	uc RackUseCase
}

// NewRackHandler membuat RackHandler.
func NewRackHandler(uc RackUseCase) *RackHandler { return &RackHandler{uc: uc} }

// Register memasang route /racks (admin).
func (h *RackHandler) Register(r fiber.Router, g Guards) {
	r.Get("/racks", g.admin(h.list)...)
	r.Post("/racks", g.admin(h.create)...)
	r.Put("/racks/:id", g.admin(h.update)...)
	r.Delete("/racks/:id", g.admin(h.delete)...)
}

func (h *RackHandler) list(c *fiber.Ctx) error {
	zoneID, err := queryID(c, "zone_id", "Zona")
	if err != nil {
		return err
	}
	rs, err := h.uc.List(c.UserContext(), zoneID)
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, mapSlice(rs, toRackResponse))
}

func (h *RackHandler) create(c *fiber.Ctx) error {
	var req rackRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	r, err := h.uc.Create(c.UserContext(), req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusCreated, toRackResponse(r))
}

func (h *RackHandler) update(c *fiber.Ctx) error {
	id, err := paramID(c, rackNotFoundMsg)
	if err != nil {
		return err
	}
	var req rackRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	r, err := h.uc.Update(c.UserContext(), id, req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toRackResponse(r))
}

func (h *RackHandler) delete(c *fiber.Ctx) error {
	id, err := paramID(c, rackNotFoundMsg)
	if err != nil {
		return err
	}
	if err := h.uc.Delete(c.UserContext(), id); err != nil {
		return err
	}
	return c.SendStatus(fiber.StatusNoContent)
}
