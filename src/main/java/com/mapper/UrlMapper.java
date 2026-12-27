package com.mapper;

import com.dto.ClickEventResponse;
import com.dto.UrlResponse;
import com.entity.ClickEvent;
import com.entity.UrlData;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UrlMapper {
    UrlResponse toUrlResponse(UrlData urlData, String shortUrl);

    ClickEventResponse toClickResponse(ClickEvent clickEvent);
}
