package httpapi

import (
	"context"
	"net/url"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// ItemUseCase adalah kebutuhan handler barang; dipenuhi *usecase.ItemService.
type ItemUseCase interface {
	Search(ctx context.Context, q string, limit *int) ([]domain.ScoredItem, error)
	GetByBarcode(ctx context.Context, barcode string) (domain.Item, error)
	Get(ctx context.Context, id int64) (domain.Item, error)
	List(ctx context.Context, f domain.ItemFilter, page, perPage *int) (domain.ItemPage, error)
	Create(ctx context.Context, in domain.ItemInput) (domain.Item, error)
	Update(ctx context.Context, id int64, in domain.ItemInput) (domain.Item, error)
	Delete(ctx context.Context, id int64) error
}

// itemRequest adalah body POST/PUT /items.
type itemRequest struct {
	SKU     string `json:"sku"`
	Name    string `json:"name"`
	Barcode string `json:"barcode"`
	RackID  int64  `json:"rack_id"`
	Level   int    `json:"level"`
}

func (r itemRequest) toInput() domain.ItemInput {
	return domain.ItemInput{SKU: r.SKU, Name: r.Name, Barcode: r.Barcode, RackID: r.RackID, Level: r.Level}
}

// itemResponse adalah objek Item (api-contract.md §2.5).
type itemResponse struct {
	ID        int64            `json:"id"`
	SKU       string           `json:"sku"`
	Name      string           `json:"name"`
	Barcode   string           `json:"barcode"`
	Location  locationResponse `json:"location"`
	CreatedAt string           `json:"created_at"`
	UpdatedAt string           `json:"updated_at"`
}

// searchResultResponse adalah Item + score (GET /items/search).
type searchResultResponse struct {
	itemResponse
	Score int `json:"score"`
}

type pageMeta struct {
	Page    int `json:"page"`
	PerPage int `json:"per_page"`
	Total   int `json:"total"`
}

func toItemResponse(it domain.Item) itemResponse {
	return itemResponse{
		ID: it.ID, SKU: it.SKU, Name: it.Name, Barcode: it.Barcode,
		Location:  toLocationResponse(it.Location),
		CreatedAt: formatTime(it.CreatedAt), UpdatedAt: formatTime(it.UpdatedAt),
	}
}

const itemNotFoundMsg = "Barang tidak ditemukan"

// ItemHandler menangani /items (F2, F3, F4, F6).
type ItemHandler struct {
	uc ItemUseCase
}

// NewItemHandler membuat ItemHandler.
func NewItemHandler(uc ItemUseCase) *ItemHandler { return &ItemHandler{uc: uc} }

// Register memasang route barang. Route statis (search, by-barcode) didaftarkan sebelum /items/:id.
func (h *ItemHandler) Register(r fiber.Router, g Guards) {
	r.Get("/items/search", g.login(h.search)...)
	r.Get("/items/by-barcode/:barcode", g.login(h.byBarcode)...)
	r.Get("/items/:id", g.login(h.get)...)
	r.Get("/items", g.admin(h.list)...)
	r.Post("/items", g.admin(h.create)...)
	r.Put("/items/:id", g.admin(h.update)...)
	r.Delete("/items/:id", g.admin(h.delete)...)
}

func (h *ItemHandler) search(c *fiber.Ctx) error {
	limit, err := queryInt(c, "limit", "Limit")
	if err != nil {
		return err
	}
	res, err := h.uc.Search(c.UserContext(), c.Query("q"), limit)
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, mapSlice(res, func(s domain.ScoredItem) searchResultResponse {
		return searchResultResponse{itemResponse: toItemResponse(s.Item), Score: s.Score}
	}))
}

func (h *ItemHandler) byBarcode(c *fiber.Ctx) error {
	barcode, err := url.PathUnescape(c.Params("barcode"))
	if err != nil {
		barcode = c.Params("barcode")
	}
	it, err := h.uc.GetByBarcode(c.UserContext(), barcode)
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toItemResponse(it))
}

func (h *ItemHandler) get(c *fiber.Ctx) error {
	id, err := paramID(c, itemNotFoundMsg)
	if err != nil {
		return err
	}
	it, err := h.uc.Get(c.UserContext(), id)
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toItemResponse(it))
}

func (h *ItemHandler) list(c *fiber.Ctx) error {
	page, err := queryInt(c, "page", "Halaman")
	if err != nil {
		return err
	}
	perPage, err := queryInt(c, "per_page", "Jumlah per halaman")
	if err != nil {
		return err
	}
	zoneID, err := queryID(c, "zone_id", "Zona")
	if err != nil {
		return err
	}
	rackID, err := queryID(c, "rack_id", "Rak")
	if err != nil {
		return err
	}
	res, err := h.uc.List(c.UserContext(), domain.ItemFilter{Query: c.Query("q"), ZoneID: zoneID, RackID: rackID}, page, perPage)
	if err != nil {
		return err
	}
	return c.Status(fiber.StatusOK).JSON(fiber.Map{
		"data": mapSlice(res.Items, toItemResponse),
		"meta": pageMeta{Page: res.Page, PerPage: res.PerPage, Total: res.Total},
	})
}

func (h *ItemHandler) create(c *fiber.Ctx) error {
	var req itemRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	it, err := h.uc.Create(c.UserContext(), req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusCreated, toItemResponse(it))
}

func (h *ItemHandler) update(c *fiber.Ctx) error {
	id, err := paramID(c, itemNotFoundMsg)
	if err != nil {
		return err
	}
	var req itemRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	it, err := h.uc.Update(c.UserContext(), id, req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toItemResponse(it))
}

func (h *ItemHandler) delete(c *fiber.Ctx) error {
	id, err := paramID(c, itemNotFoundMsg)
	if err != nil {
		return err
	}
	if err := h.uc.Delete(c.UserContext(), id); err != nil {
		return err
	}
	return c.SendStatus(fiber.StatusNoContent)
}
