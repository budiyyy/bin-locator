package httpapi

import (
	"context"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// AuthUseCase adalah kebutuhan handler auth; dipenuhi *usecase.AuthService.
type AuthUseCase interface {
	Login(ctx context.Context, in domain.LoginInput) (domain.LoginResult, error)
	Logout(ctx context.Context, token string) error
}

type loginRequest struct {
	Username string `json:"username"`
	Password string `json:"password"`
}

type loginResponse struct {
	Token     string       `json:"token"`
	ExpiresAt string       `json:"expires_at"`
	User      userResponse `json:"user"`
}

// AuthHandler menangani /auth/* (F1).
type AuthHandler struct {
	uc           AuthUseCase
	loginLimiter fiber.Handler
}

// NewAuthHandler membuat AuthHandler; loginLimiter membatasi percobaan login (10/menit/IP, tech.md §3.6).
func NewAuthHandler(uc AuthUseCase, loginLimiter fiber.Handler) *AuthHandler {
	return &AuthHandler{uc: uc, loginLimiter: loginLimiter}
}

// Register memasang POST /auth/login (publik), POST /auth/logout dan GET /auth/me (login).
func (h *AuthHandler) Register(r fiber.Router, g Guards) {
	r.Post("/auth/login", h.loginLimiter, h.login)
	r.Post("/auth/logout", g.login(h.logout)...)
	r.Get("/auth/me", g.login(h.me)...)
}

func (h *AuthHandler) login(c *fiber.Ctx) error {
	var req loginRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	res, err := h.uc.Login(c.UserContext(), domain.LoginInput{Username: req.Username, Password: req.Password})
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, loginResponse{
		Token: res.Token, ExpiresAt: formatTime(res.ExpiresAt), User: toUserResponse(res.User),
	})
}

func (h *AuthHandler) logout(c *fiber.Ctx) error {
	token, _ := c.Locals(localToken).(string)
	if err := h.uc.Logout(c.UserContext(), token); err != nil {
		return err
	}
	return c.SendStatus(fiber.StatusNoContent)
}

func (h *AuthHandler) me(c *fiber.Ctx) error {
	return sendData(c, fiber.StatusOK, toUserResponse(currentUser(c)))
}
