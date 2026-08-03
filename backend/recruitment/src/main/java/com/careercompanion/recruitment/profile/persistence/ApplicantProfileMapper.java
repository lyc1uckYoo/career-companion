package com.careercompanion.recruitment.profile.persistence;

import com.careercompanion.recruitment.profile.domain.EducationLevel;
import com.careercompanion.recruitment.profile.domain.Gender;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ApplicantProfileMapper {

    @Select("""
            SELECT
                a.id AS applicant_id,
                a.username,
                a.nickname AS display_name,
                a.avatar_url,
                a.phone,
                a.email,
                p.applicant_id AS profile_applicant_id,
                p.gender,
                p.school_name,
                p.major_name,
                p.education_level,
                p.graduation_year,
                p.version AS profile_version,
                p.created_at AS profile_created_at,
                p.updated_at AS profile_updated_at
            FROM applicant_account a
            LEFT JOIN applicant_profile p ON p.applicant_id = a.id
            WHERE a.id = #{applicantId}
              AND a.status = 'ACTIVE'
            """)
    ApplicantProfileRow findByApplicantId(@Param("applicantId") long applicantId);

    @Update("""
            UPDATE applicant_account
            SET nickname = #{displayName},
                avatar_url = #{avatarUrl},
                phone = #{phone},
                email = #{email},
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{applicantId}
              AND status = 'ACTIVE'
            """)
    int updateAccountFields(
            @Param("applicantId") long applicantId,
            @Param("displayName") String displayName,
            @Param("avatarUrl") String avatarUrl,
            @Param("phone") String phone,
            @Param("email") String email
    );

    @Insert("""
            INSERT INTO applicant_profile
                (applicant_id, gender, school_name, major_name, education_level,
                 graduation_year, version)
            VALUES
                (#{applicantId}, #{gender}, #{schoolName}, #{majorName}, #{educationLevel},
                 #{graduationYear}, 1)
            """)
    int insertProfile(
            @Param("applicantId") long applicantId,
            @Param("gender") Gender gender,
            @Param("schoolName") String schoolName,
            @Param("majorName") String majorName,
            @Param("educationLevel") EducationLevel educationLevel,
            @Param("graduationYear") Integer graduationYear
    );

    @Update("""
            UPDATE applicant_profile
            SET gender = #{gender},
                school_name = #{schoolName},
                major_name = #{majorName},
                education_level = #{educationLevel},
                graduation_year = #{graduationYear},
                version = version + 1,
                updated_at = CURRENT_TIMESTAMP(3)
            WHERE applicant_id = #{applicantId}
              AND version = #{expectedVersion}
            """)
    int updateProfile(
            @Param("applicantId") long applicantId,
            @Param("expectedVersion") long expectedVersion,
            @Param("gender") Gender gender,
            @Param("schoolName") String schoolName,
            @Param("majorName") String majorName,
            @Param("educationLevel") EducationLevel educationLevel,
            @Param("graduationYear") Integer graduationYear
    );
}
