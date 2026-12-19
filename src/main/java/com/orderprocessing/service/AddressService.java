package com.orderprocessing.service;

import com.orderprocessing.dto.request.AddressRequest;
import com.orderprocessing.dto.response.AddressResponse;

import java.util.List;

public interface AddressService {

    List<AddressResponse> listAddresses(Long userId);

    AddressResponse getAddress(Long userId, Long addressId);

    AddressResponse createAddress(Long userId, AddressRequest request);

    AddressResponse updateAddress(Long userId, Long addressId, AddressRequest request);

    void deleteAddress(Long userId, Long addressId);
}
