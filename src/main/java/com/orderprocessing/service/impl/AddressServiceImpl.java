package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.AddressRequest;
import com.orderprocessing.dto.response.AddressResponse;
import com.orderprocessing.entity.Address;
import com.orderprocessing.entity.User;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.AddressRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.service.AddressService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AddressServiceImpl implements AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;

    public AddressServiceImpl(AddressRepository addressRepository,
                              UserRepository userRepository,
                              DtoMapper dtoMapper) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddressResponse> listAddresses(Long userId) {
        return addressRepository.findByUserIdOrderByDefaultAddressDescIdAsc(userId).stream()
                .map(dtoMapper::toAddressResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AddressResponse getAddress(Long userId, Long addressId) {
        return dtoMapper.toAddressResponse(findOwnedAddress(userId, addressId));
    }

    @Override
    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean makeDefault = Boolean.TRUE.equals(request.defaultAddress());
        if (makeDefault) {
            clearExistingDefault(userId);
        }

        Address address = new Address(
                user,
                request.fullName().trim(),
                request.phone().trim(),
                request.line1().trim(),
                normalizeNullable(request.line2()),
                request.city().trim(),
                request.state().trim(),
                request.postalCode().trim(),
                request.country().trim(),
                makeDefault
        );
        return dtoMapper.toAddressResponse(addressRepository.save(address));
    }

    @Override
    @Transactional
    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest request) {
        Address address = findOwnedAddress(userId, addressId);
        boolean makeDefault = Boolean.TRUE.equals(request.defaultAddress());
        if (makeDefault && !address.isDefaultAddress()) {
            clearExistingDefault(userId);
        }

        address.setFullName(request.fullName().trim());
        address.setPhone(request.phone().trim());
        address.setLine1(request.line1().trim());
        address.setLine2(normalizeNullable(request.line2()));
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setPostalCode(request.postalCode().trim());
        address.setCountry(request.country().trim());
        address.setDefaultAddress(makeDefault);

        return dtoMapper.toAddressResponse(addressRepository.save(address));
    }

    @Override
    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        Address address = findOwnedAddress(userId, addressId);
        addressRepository.delete(address);
    }

    private Address findOwnedAddress(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found with id: " + addressId));
    }

    private void clearExistingDefault(Long userId) {
        List<Address> existing = addressRepository.findByUserIdOrderByDefaultAddressDescIdAsc(userId);
        for (Address addr : existing) {
            if (addr.isDefaultAddress()) {
                addr.setDefaultAddress(false);
            }
        }
        addressRepository.saveAll(existing);
    }

    private String normalizeNullable(String value) {
        return value == null ? null : value.trim();
    }
}
