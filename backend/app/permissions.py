"""Kiểm tra quyền: xem/học được bộ của mình hoặc bộ công khai; chỉ chủ sở hữu được sửa/xóa.

Bộ riêng tư của người khác trả về 404 (không để lộ là bộ đó có tồn tại).
"""
from fastapi import HTTPException, status
from sqlalchemy import or_
from sqlalchemy.orm import Session

from app.models import Card, Deck, User

NOT_FOUND_DECK = "Không tìm thấy bộ thẻ"
NOT_FOUND_CARD = "Không tìm thấy từ vựng"
NOT_OWNER = "Bạn không phải chủ sở hữu bộ thẻ này"


def can_view(deck: Deck, user: User) -> bool:
    return deck.owner_id == user.id or deck.is_public


def viewable_clause(user: User):
    """Điều kiện SQL: bộ thẻ người dùng được xem."""
    return or_(Deck.owner_id == user.id, Deck.is_public.is_(True))


def get_viewable_deck(db: Session, deck_id: int, user: User) -> Deck:
    deck = db.get(Deck, deck_id)
    if deck is None or not can_view(deck, user):
        raise HTTPException(status.HTTP_404_NOT_FOUND, NOT_FOUND_DECK)
    return deck


def get_owned_deck(db: Session, deck_id: int, user: User) -> Deck:
    deck = get_viewable_deck(db, deck_id, user)
    if deck.owner_id != user.id:
        raise HTTPException(status.HTTP_403_FORBIDDEN, NOT_OWNER)
    return deck


def get_viewable_card(db: Session, card_id: int, user: User) -> Card:
    card = db.get(Card, card_id)
    if card is None or not can_view(card.deck, user):
        raise HTTPException(status.HTTP_404_NOT_FOUND, NOT_FOUND_CARD)
    return card


def get_owned_card(db: Session, card_id: int, user: User) -> Card:
    card = get_viewable_card(db, card_id, user)
    if card.deck.owner_id != user.id:
        raise HTTPException(status.HTTP_403_FORBIDDEN, NOT_OWNER)
    return card
