package com.obill.app.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Streaming

interface SellerApi {

    @POST("api/seller/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("api/seller/logout")
    suspend fun logout(): ApiMessageResponse

    @GET("api/seller/dashboard")
    suspend fun dashboard(): DashboardEnvelope

    @GET("api/seller/paket")
    suspend fun paket(): PaketEnvelope

    @GET("api/seller/devices")
    suspend fun devices(): DevicesEnvelope

    @POST("api/seller/submit_sale")
    suspend fun submitSale(@Body body: SubmitSaleRequest): SubmitSaleResponse

    @GET("api/seller/history")
    suspend fun history(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
    ): HistoryEnvelope

    @GET("api/seller/receipt")
    suspend fun receipt(@Query("id") id: Int): ReceiptEnvelope

    @POST("api/seller/resend_receipt")
    suspend fun resendReceipt(@Body body: ResendReceiptRequest): ApiMessageResponse

    @GET("api/seller/laporan")
    suspend fun laporan(
        @Query("date_dari") dateDari: String,
        @Query("date_sampai") dateSampai: String,
    ): LaporanEnvelope

    @Streaming
    @GET("api/seller/laporan_pdf")
    suspend fun laporanPdf(
        @Query("date_dari") dateDari: String,
        @Query("date_sampai") dateSampai: String,
    ): ResponseBody

    @POST("api/seller/history_quota")
    suspend fun historyQuota(@Body body: HistoryQuotaRequest): ResponseBody

    @POST("api/seller/remove_expired_user")
    suspend fun removeExpired(@Body body: RemoveExpiredRequest): ApiMessageResponse

    @GET("api/seller/profile")
    suspend fun profile(): ProfileEnvelope

    @POST("api/seller/update_profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): Response<UpdateProfileEnvelope>

    /** Body: `multipart/form-data` (`photo` dan/atau `remove_photo`). */
    @POST("api/seller/update_profile_photo")
    suspend fun updateProfilePhoto(@Body body: RequestBody): Response<UpdateProfileEnvelope>

    @GET("api/seller/saldo_topup_history")
    suspend fun saldoTopupHistory(
        @Query("user_id") userId: Int? = null,
        @Query("month") month: Int? = null,
        @Query("year") year: Int? = null,
    ): SaldoTopupHistoryEnvelope

    // —— PPOB ——

    @GET("api/seller/ppob/catalog")
    suspend fun ppobCatalog(
        @Query("cmd") cmd: String = "prepaid",
        @Query("category") category: String? = null,
        @Query("brand") brand: String? = null,
        @Query("type") type: String? = null,
        @Query("code") code: String? = null,
    ): Response<PpobCatalogResponse>

    @GET("api/seller/ppob/sync_status")
    suspend fun ppobSyncStatus(): Response<PpobSyncStatusResponse>

    /** Status / job sync katalog Digiflazz (`action=status`). */
    @GET("api/seller/ppob/sync_products")
    suspend fun ppobSyncProductsStatus(
        @Query("action") action: String = "status",
    ): Response<PpobSyncProductsResponse>

    /** Mulai sync katalog Digiflazz. */
    @POST("api/seller/ppob/sync_products")
    suspend fun ppobSyncProductsStart(
        @Body body: PpobSyncProductsRequest = PpobSyncProductsRequest(action = "start"),
    ): Response<PpobSyncProductsResponse>

    @GET("api/seller/ppob/balance")
    suspend fun ppobBalance(): Response<PpobBalanceResponse>

    /** Whitelist akses menu PPOB (selalu 200 bila token valid). */
    @GET("api/seller/ppob/access")
    suspend fun ppobAccess(): Response<SellerFeaturesResponse>

    @GET("api/seller/features")
    suspend fun sellerFeatures(): Response<SellerFeaturesResponse>

    @POST("api/seller/ppob/cek_nama")
    suspend fun ppobCekNama(@Body body: PpobCekNamaRequest): Response<PpobCekNamaResponse>

    @POST("api/seller/ppob/topup")
    suspend fun ppobTopup(@Body body: PpobTopupRequest): Response<PpobActionResponse>

    @POST("api/seller/ppob/inquiry")
    suspend fun ppobInquiry(@Body body: PpobInquiryRequest): Response<PpobActionResponse>

    @POST("api/seller/ppob/pay_pasca")
    suspend fun ppobPayPasca(@Body body: PpobPayPascaRequest): Response<PpobActionResponse>

    @GET("api/seller/ppob/transaction")
    suspend fun ppobTransaction(@Query("ref_id") refId: String): Response<PpobTransactionDetailResponse>

    @GET("api/seller/ppob/transactions")
    suspend fun ppobTransactions(
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("status") status: String? = null,
    ): Response<PpobTransactionsResponse>
}
