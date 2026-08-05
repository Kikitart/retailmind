package com.retailmind.server.mapper;

import com.retailmind.server.dto.transfer.TransferSourceCandidateRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TransferSuggestionMapper {

    List<TransferSourceCandidateRow> selectSourceCandidates(
            @Param("targetStoreId") Long targetStoreId,
            @Param("productId") Long productId
    );
}
