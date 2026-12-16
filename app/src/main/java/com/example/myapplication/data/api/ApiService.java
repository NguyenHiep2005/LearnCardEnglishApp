package com.example.myapplication.data.api;

import com.example.myapplication.data.model.Dtos.*;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/** Các endpoint của backend FastAPI (xem backend/README.md). */
public interface ApiService {

    @POST("auth/register") Call<TokenOut> register(@Body RegisterIn body);
    @POST("auth/login") Call<TokenOut> login(@Body LoginIn body);
    @GET("auth/me") Call<UserOut> me();
    @PUT("auth/me") Call<UserOut> updateMe(@Body UserUpdate body);
    @POST("auth/change-password") Call<Void> changePassword(@Body ChangePasswordIn body);
    @POST("auth/forgot-password") Call<Void> forgotPassword(@Body ForgotPasswordIn body);
    @POST("auth/reset-password") Call<TokenOut> resetPassword(@Body ResetPasswordIn body);

    @GET("decks") Call<List<DeckOut>> decks(@Query("q") String q, @Query("scope") String scope);
    @POST("decks") Call<DeckOut> createDeck(@Body DeckIn body);
    @GET("decks/{id}") Call<DeckOut> deck(@Path("id") int id);
    @PUT("decks/{id}") Call<DeckOut> updateDeck(@Path("id") int id, @Body DeckIn body);
    @DELETE("decks/{id}") Call<Void> deleteDeck(@Path("id") int id);
    @POST("decks/{id}/copy") Call<DeckOut> copyDeck(@Path("id") int id);

    @GET("decks/{id}/cards") Call<List<CardOut>> cards(@Path("id") int deckId);
    @POST("decks/{id}/cards") Call<CardOut> createCard(@Path("id") int deckId, @Body CardIn body);
    @PUT("cards/{id}") Call<CardOut> updateCard(@Path("id") int cardId, @Body CardIn body);
    @DELETE("cards/{id}") Call<Void> deleteCard(@Path("id") int cardId);

    @GET("decks/{id}/study") Call<StudyOut> study(@Path("id") int deckId,
                                                 @Query("new_limit") int newLimit,
                                                 @Query("review_limit") int reviewLimit);
    @POST("cards/{id}/review") Call<ReviewOut> review(@Path("id") int cardId, @Body ReviewIn body);

    @GET("stats") Call<StatsOut> stats();
}
